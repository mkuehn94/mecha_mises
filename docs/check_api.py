"""Offline check of the Spring MVC mappings currently used here. Requires PyYAML."""
import re
from pathlib import Path

import yaml


DOCS = Path(__file__).resolve().parent
API = "/api/v1"


class ContractLoader(yaml.SafeLoader):
    def construct_mapping(self, node, deep=False):
        result = super().construct_mapping(node, deep)
        if len(result) != len(node.value):
            raise SystemExit(f"Duplicate mapping key near line {node.start_mark.line + 1}")
        return result


def mappings():
    for source in (DOCS.parent / "src/main/java").rglob("*.java"):
        code = source.read_text()
        prefix = re.search(r'@RequestMapping\("([^"]+)"\)', code)
        constants = dict(re.findall(r'static final String (\w+) = "([^"]+)";', code))
        for method, arg in re.findall(r'@(Get|Post|Delete|Put|Patch)Mapping(?:\(([^)]*)\))?', code):
            path = prefix[1] if prefix else ""
            for part in arg.split("+"):
                part = part.strip()
                path += constants.get(part, part.strip('"'))
            if path.startswith(API + "/"):
                yield method.lower(), path[len(API):]


def main():
    spec = yaml.load((DOCS / "openapi.yaml").read_text(), Loader=ContractLoader)
    expected = set(mappings())
    paths = spec["paths"]
    found = {(verb, path) for path, methods in paths.items() for verb in methods}
    if expected != found:
        raise SystemExit(f"Undocumented: {sorted(expected-found)}. Unknown: {sorted(found-expected)}.")
    operations = set()
    for verb, path in found:
        operation = paths[path][verb]
        variables = set(re.findall(r"{(\w+)}", path))
        parameters = {p["name"] for p in operation.get("parameters", []) if p["in"] == "path"}
        if variables != parameters or operation["operationId"] in operations:
            raise SystemExit(f"Check parameters and operationId: {verb} {path}")
        operations.add(operation["operationId"])
    for ref in re.findall(r'#/components/(\w+)/(\w+)', (DOCS / "openapi.yaml").read_text()):
        if ref[1] not in spec["components"][ref[0]]:
            raise SystemExit(f"Unknown reference: {ref}")
    print(f"{len(found)} matching operations.")


if __name__ == "__main__":
    main()
