#!/usr/bin/env python3
"""Static checks for the YSM/Forge mixin packaging rules that *crash at runtime, not at build time*.

Why this exists
---------------
This mod ships `"required": false` + `injectors.defaultRequire = 0`, so Mixin failures are only
logged as warnings. Two real bugs still crashed the world:

  1. `DamageSourceContext` lived in `com.example.blueshield.mixin`, the package declared as the
     mixin package in `blueshield.mixins.json`. Mixin owns every class in that package and throws
     `IllegalClassLoadError: ... is in a defined mixin package ... and cannot be referenced directly`
     the first time the class is referenced (i.e. the first hit that reaches CombatRules).
  2. `LivingEntityMixin#blueshield$captureSource` was injected into a `...F` method but ended with
     `CallbackInfo` instead of `CallbackInfoReturnable`, so the whole mixin class failed to apply.

Checks performed on a built jar:
  * every class inside a declared mixin package is a declared mixin (or its nested class);
  * no class references another class inside a mixin package directly;
  * each `@Inject` handler's last parameter matches the target method's return type
    (`CallbackInfo` for void targets, `CallbackInfoReturnable` otherwise) and its arity matches.

Usage:
    python3 tools/mixin_lint.py build/libs/blueshield-1.3.4.jar
Exit code 0 = clean, 1 = problems found. Pure stdlib; no ASM, no Gradle.
"""

from __future__ import annotations

import json
import sys
import zipfile
from typing import Dict, List, Optional, Tuple

CALLBACK_INFO = "Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;"
CALLBACK_RETURNABLE = "Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;"
INJECT_ANN = "Lorg/spongepowered/asm/mixin/injection/Inject;"


class Reader:
    def __init__(self, data: bytes) -> None:
        self.data = data
        self.i = 0

    def u1(self) -> int:
        value = self.data[self.i]
        self.i += 1
        return value

    def u2(self) -> int:
        value = (self.data[self.i] << 8) | self.data[self.i + 1]
        self.i += 2
        return value

    def u4(self) -> int:
        value = int.from_bytes(self.data[self.i:self.i + 4], "big")
        self.i += 4
        return value

    def take(self, count: int) -> bytes:
        value = self.data[self.i:self.i + count]
        self.i += count
        return value


def parse_constant_pool(reader: Reader) -> List[object]:
    count = reader.u2()
    pool: List[object] = [None] * count
    index = 1
    while index < count:
        tag = reader.u1()
        if tag == 1:  # Utf8
            pool[index] = ("utf8", reader.take(reader.u2()).decode("utf-8", "replace"))
        elif tag in (3, 4):  # Integer, Float
            pool[index] = ("raw", reader.take(4))
        elif tag in (5, 6):  # Long, Double take two slots
            pool[index] = ("raw", reader.take(8))
            index += 1
        elif tag == 7:  # Class
            pool[index] = ("class", reader.u2())
        elif tag == 8:  # String
            pool[index] = ("string", reader.u2())
        elif tag in (9, 10, 11, 12, 17, 18):  # refs / NameAndType / Dynamic / InvokeDynamic
            pool[index] = ("pair", (reader.u2(), reader.u2()))
        elif tag == 15:  # MethodHandle
            pool[index] = ("mh", (reader.u1(), reader.u2()))
        elif tag == 16:  # MethodType
            pool[index] = ("mt", reader.u2())
        elif tag in (19, 20):  # Module, Package
            pool[index] = ("modpkg", reader.u2())
        else:
            raise ValueError("unknown constant pool tag %d" % tag)
        index += 1
    return pool


def utf8(pool: List[object], index: int) -> str:
    entry = pool[index]
    if not entry or entry[0] != "utf8":
        raise ValueError("constant pool entry %d is not Utf8" % index)
    return entry[1]


def skip_member(reader: Reader) -> None:
    reader.u2()  # access
    reader.u2()  # name
    reader.u2()  # descriptor
    for _ in range(reader.u2()):
        reader.u2()
        reader.take(reader.u4())


def parse_element_value(reader: Reader, pool: List[object]):
    tag = chr(reader.u1())
    if tag == "s":
        return ("utf8", utf8(pool, reader.u2()))
    if tag in "BCDFIJSZ":
        return ("num", pool[reader.u2()])
    if tag == "e":
        return ("enum", utf8(pool, reader.u2()), utf8(pool, reader.u2()))
    if tag == "c":
        return ("class", utf8(pool, reader.u2()))
    if tag == "@":
        return ("ann", parse_annotation(reader, pool))
    if tag == "[":
        return ("arr", [parse_element_value(reader, pool) for _ in range(reader.u2())])
    raise ValueError("unknown annotation element tag %r" % tag)


def parse_annotation(reader: Reader, pool: List[object]) -> Tuple[str, Dict[str, object]]:
    ann_type = utf8(pool, reader.u2())
    values: Dict[str, object] = {}
    for _ in range(reader.u2()):
        name = utf8(pool, reader.u2())
        values[name] = parse_element_value(reader, pool)
    return ann_type, values


def parse_descriptor(desc: str) -> Tuple[List[str], str]:
    """Split '(Lfoo;F)[Lbar;' style descriptors into (argument types, return type)."""
    if not desc.startswith("(") or ")" not in desc:
        raise ValueError("bad descriptor %r" % desc)
    close = desc.rindex(")")
    args: List[str] = []
    i = 1
    while i < close:
        start = i
        if desc[i] == "[":
            while desc[i] == "[":
                i += 1
            if desc[i] == "L":
                i = desc.index(";", i) + 1
            else:
                i += 1
        elif desc[i] == "L":
            i = desc.index(";", i) + 1
        else:
            i += 1
        args.append(desc[start:i])
    return args, desc[close + 1:]


class ClassInfo:
    def __init__(self, name: str, data: bytes) -> None:
        self.name = name
        self.pool: List[object] = []
        self.methods: List[Dict[str, object]] = []
        self._read(data)

    def _read(self, data: bytes) -> None:
        reader = Reader(data)
        if reader.u4() != 0xCAFEBABE:
            raise ValueError("not a class file")
        reader.u2()
        reader.u2()
        self.pool = parse_constant_pool(reader)
        reader.u2()  # access flags
        reader.u2()  # this class
        reader.u2()  # super class
        reader.take(2 * reader.u2())  # interfaces
        for _ in range(reader.u2()):
            skip_member(reader)
        for _ in range(reader.u2()):
            self.methods.append(self._read_method(reader))

    def _read_method(self, reader: Reader) -> Dict[str, object]:
        access = reader.u2()
        name = utf8(self.pool, reader.u2())
        desc = utf8(self.pool, reader.u2())
        annotations: List[Tuple[str, Dict[str, object]]] = []
        for _ in range(reader.u2()):
            attr_name = utf8(self.pool, reader.u2())
            length = reader.u4()
            chunk = reader.take(length)
            if attr_name == "RuntimeVisibleAnnotations":
                ann_reader = Reader(chunk)
                for _ in range(ann_reader.u2()):
                    annotations.append(parse_annotation(ann_reader, self.pool))
        return {"access": access, "name": name, "descriptor": desc, "annotations": annotations}

    def referenced_classes(self) -> List[str]:
        out = []
        for entry in self.pool:
            if entry and entry[0] == "class":
                out.append(utf8(self.pool, entry[1]))
        return out


def load_mixin_configs(archive: zipfile.ZipFile) -> List[Dict[str, object]]:
    configs = []
    for entry in archive.namelist():
        if entry.endswith(".mixins.json"):
            with archive.open(entry) as handle:
                configs.append(json.loads(handle.read().decode("utf-8")))
    return configs


def main(argv: List[str]) -> int:
    if len(argv) != 2:
        print("usage: python3 tools/mixin_lint.py <mod.jar>")
        return 2
    jar = argv[1]
    errors: List[str] = []
    warnings: List[str] = []

    with zipfile.ZipFile(jar) as archive:
        configs = load_mixin_configs(archive)
        if not configs:
            print("no *.mixins.json in %s" % jar)
            return 0

        classes: Dict[str, ClassInfo] = {}
        for entry in archive.namelist():
            if entry.endswith(".class"):
                info = ClassInfo(entry[:-6], archive.read(entry))
                classes[info.name] = info

        declared: List[str] = []
        for config in configs:
            package = str(config.get("package", "")).replace(".", "/")
            mixin_names = []
            for key in ("mixins", "client", "server"):
                mixin_names.extend(config.get(key) or [])
            if not mixin_names:
                warnings.append("mixin config declares no mixins")
                continue
            for name in mixin_names:
                # Mixin config entries may use dots to address subpackages (e.g. "common.FooMixin").
                full = "%s/%s" % (package, name.replace(".", "/"))
                declared.append(full)
                if full not in classes:
                    errors.append("mixin %s is declared in the config but missing from the jar" % full)

            prefix = package + "/"
            for class_name in sorted(classes):
                if not class_name.startswith(prefix):
                    continue
                nested_owner = class_name.split("$")[0]
                if class_name in declared or nested_owner in declared:
                    continue
                errors.append(
                    "class %s sits inside declared mixin package %s/ but is not listed as a mixin; "
                    "it can never be loaded normally" % (class_name, package)
                )

            # Direct references into the mixin package are fatal at runtime.
            for class_name, info in sorted(classes.items()):
                for referenced in info.referenced_classes():
                    if not referenced.startswith(prefix):
                        continue
                    if referenced == class_name:
                        continue
                    if referenced.split("$")[0] == class_name.split("$")[0]:
                        continue
                    if referenced == "java/lang/Object":
                        continue
                    if referenced in declared:
                        # Loading a declared mixin directly is blocked by Mixin too, but accessor /
                        # dynamic-selector mixins are a legitimate exception, so only warn.
                        warnings.append(
                            "%s references declared mixin %s; make sure it is an accessor mixin or "
                            "a dynamic selector, otherwise Mixin rejects the classload"
                            % (class_name, referenced)
                        )
                        continue
                    errors.append(
                        "%s references %s directly; it sits in mixin package %s/ but is not a "
                        "declared mixin -> IllegalClassLoadError at runtime"
                        % (class_name, referenced, package)
                    )

        # Handler signature checks for @Inject.
        for class_name in declared:
            info = classes.get(class_name)
            if info is None:
                continue
            for method in info.methods:
                for ann_type, values in method["annotations"]:
                    if ann_type != INJECT_ANN:
                        continue
                    targets = values.get("method")
                    if targets is None:
                        continue
                    if targets[0] in ("const", "utf8"):
                        targets_list = [targets[1]]
                    elif targets[0] == "arr":
                        targets_list = [v[1] for v in targets[1] if v[0] in ("const", "utf8")]
                    else:
                        continue
                    handler_args, handler_ret = parse_descriptor(method["descriptor"])
                    if handler_ret != "V":
                        errors.append(
                            "%s#%s: @Inject handler must return void, found %s"
                            % (class_name, method["name"], handler_ret)
                        )
                    for target in targets_list:
                        try:
                            target_args, target_ret = parse_descriptor(target[target.index("("):])
                        except ValueError:
                            warnings.append(
                                "%s#%s: cannot understand @Inject target %r"
                                % (class_name, method["name"], target)
                            )
                            continue
                        if not handler_args:
                            errors.append(
                                "%s#%s: @Inject handler has no callback parameter"
                                % (class_name, method["name"])
                            )
                            continue
                        expected_callback = CALLBACK_INFO if target_ret == "V" else CALLBACK_RETURNABLE
                        actual_callback = handler_args[-1]
                        if actual_callback != expected_callback:
                            errors.append(
                                "%s#%s: target %s returns %r, so the handler must end with %s "
                                "(found %s)"
                                % (
                                    class_name,
                                    method["name"],
                                    target,
                                    target_ret,
                                    "CallbackInfo" if target_ret == "V" else "CallbackInfoReturnable",
                                    actual_callback,
                                )
                            )
                        if len(handler_args) != len(target_args) + 1:
                            errors.append(
                                "%s#%s: handler takes %d args, target %s takes %d (+ callback)"
                                % (
                                    class_name,
                                    method["name"],
                                    len(handler_args),
                                    target,
                                    len(target_args),
                                )
                            )
                        break

    for warning in warnings:
        print("WARN  " + warning)
    for error in errors:
        print("ERROR " + error)
    print(
        "%s: %d error(s), %d warning(s)"
        % (jar, len(errors), len(warnings))
    )
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
