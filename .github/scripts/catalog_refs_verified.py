"""Exits 0 when every version catalog reference in the diff on stdin resolves to a library
already in gradle/verification-metadata.xml, 1 otherwise (verification has to run).

Only the alias itself is checked: a module of a different kind could still resolve other
transitive artifacts, but every module here resolves the same JVM/Android variants."""
import re
import sys
import tomllib

CATALOG = "gradle/libs.versions.toml"
METADATA = "gradle/verification-metadata.xml"


def key(alias):
    # Gradle accessors treat -, _ and . in aliases as the same separator.
    return re.sub(r"[-_]", ".", alias)


def main():
    with open(CATALOG, "rb") as f:
        catalog = tomllib.load(f)
    with open(METADATA) as f:
        verified = set(re.findall(r'<component group="([^"]+)" name="([^"]+)" version="([^"]+)"', f.read()))
    verified_modules = {(g, n) for g, n, _ in verified}

    versions = catalog.get("versions", {})
    libraries = {key(a): spec for a, spec in catalog.get("libraries", {}).items()}
    bundles = {key(a): libs for a, libs in catalog.get("bundles", {}).items()}

    def coordinates(spec):
        if isinstance(spec, str):
            group, name, *rest = spec.split(":")
            return group, name, rest[0] if rest else None
        if "module" in spec:
            group, name = spec["module"].split(":")
        else:
            group, name = spec["group"], spec["name"]
        version = spec.get("version")  # version.ref parses as {"ref": ...}
        if isinstance(version, dict):
            version = versions.get(version.get("ref"))
        return group, name, version

    def is_verified(alias):
        group, name, version = coordinates(libraries[alias])
        if version is None:  # BOM-managed: the BOM itself is checked through its own alias
            return (group, name) in verified_modules
        return (group, name, version) in verified

    added = [l[1:] for l in sys.stdin.read().splitlines() if l.startswith("+") and not l.startswith("+++")]
    needs_verification = False
    for line in added:
        for ref in re.findall(r"\blibs\.([\w.]+)", line):
            parts = ref.split(".")
            if parts[0] == "versions":
                continue
            table, parts = (bundles, parts[1:]) if parts[0] == "bundles" else (libraries, parts)
            # Longest prefix that names an alias, so trailing calls like .get() are ignored.
            alias = next((".".join(parts[:i]) for i in range(len(parts), 0, -1) if ".".join(parts[:i]) in table), None)
            if alias is None:
                print(f"libs.{ref}: not a library or bundle alias (plugin?), verification needed")
                needs_verification = True
                continue
            members = [key(m) for m in bundles[alias]] if table is bundles else [alias]
            missing = [m for m in members if not is_verified(m)]
            if missing:
                print(f"libs.{ref}: not in verification metadata yet: {', '.join(missing)}")
                needs_verification = True
            else:
                print(f"libs.{ref}: already in verification metadata")
    return 1 if needs_verification else 0


if __name__ == "__main__":
    sys.exit(main())
