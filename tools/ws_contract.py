#!/usr/bin/env python3
"""The websocket contract (docs/RELEASE-TRACKS.md, rule 1: additive only).

Reads every `@websocket_api.websocket_command({...})` in custom_components/church_drive and lists each command with its required and optional fields.
`contract/ws_commands.json` is the committed list. The test (test/ws_contract_test.py) fails when a command or a field in that list is missing or has
changed from required to optional or back, which is what would break an app that is older or newer than the integration. A NEW command or a new
OPTIONAL field is fine: add it to the list with `python3 tools/ws_contract.py --write`.

  python3 tools/ws_contract.py            # print what the code has now
  python3 tools/ws_contract.py --write    # add what is new to contract/ws_commands.json (never removes or changes an entry)
"""

from __future__ import annotations

import ast
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PKG = ROOT / "custom_components" / "church_drive"
CONTRACT = ROOT / "contract" / "ws_commands.json"


def _constants() -> dict[str, str]:
    out: dict[str, str] = {}
    for node in ast.parse((PKG / "const.py").read_text()).body:
        if isinstance(node, ast.Assign) and isinstance(node.value, ast.Constant) and isinstance(node.value.value, str):
            for target in node.targets:
                if isinstance(target, ast.Name):
                    out[target.id] = node.value.value
    return out


def _text(node: ast.AST, consts: dict[str, str]) -> str | None:
    if isinstance(node, ast.Constant) and isinstance(node.value, str):
        return node.value
    if isinstance(node, ast.Name):
        return consts.get(node.id)
    return None


def current() -> dict[str, dict[str, list[str]]]:
    """Every command the code registers with a literal schema: {type: {"required": [...], "optional": [...]}}."""
    consts = _constants()
    found: dict[str, dict[str, list[str]]] = {}
    for path in sorted(PKG.glob("*.py")):
        for node in ast.walk(ast.parse(path.read_text())):
            if not isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)):
                continue
            for dec in node.decorator_list:
                if not (isinstance(dec, ast.Call) and getattr(dec.func, "attr", "") == "websocket_command" and dec.args and isinstance(dec.args[0], ast.Dict)):
                    continue
                required: list[str] = []
                optional: list[str] = []
                kind = None
                for key in dec.args[0].keys:
                    if not (isinstance(key, ast.Call) and getattr(key.func, "attr", "") in ("Required", "Optional") and key.args):
                        continue
                    name = _text(key.args[0], consts)
                    if name is None:
                        continue
                    if name == "type" and key.func.attr == "Required":
                        kind = _text(dec.args[0].values[dec.args[0].keys.index(key)], consts)
                    (required if key.func.attr == "Required" else optional).append(name)
                if kind:
                    found[kind] = {"required": sorted(f for f in required if f != "type"), "optional": sorted(optional)}
    return found


def problems(committed: dict, now: dict) -> list[str]:
    """What in the committed contract the code no longer honours (empty when it is all still true)."""
    out = []
    for cmd, spec in committed.items():
        if cmd not in now:
            out.append(f"{cmd}: command removed or renamed")
            continue
        have = now[cmd]
        for field in spec["required"]:
            if field not in have["required"]:
                out.append(f"{cmd}: required field '{field}' removed, or made optional")
        for field in spec["optional"]:
            if field not in have["required"] and field not in have["optional"]:
                out.append(f"{cmd}: optional field '{field}' removed")
        for field in have["required"]:
            if field not in spec["required"]:
                out.append(f"{cmd}: new REQUIRED field '{field}' (an older app would not send it); make it optional")
    return out


def main(argv: list[str]) -> int:
    now = current()
    if "--write" in argv:
        committed = json.loads(CONTRACT.read_text()) if CONTRACT.exists() else {}
        bad = problems(committed, now)
        if bad:
            print("Not written: this would break the contract:\n  " + "\n  ".join(bad))
            return 1
        for cmd, spec in now.items():
            old = committed.get(cmd, {"required": [], "optional": []})
            committed[cmd] = {"required": sorted(set(old["required"]) | set(spec["required"])), "optional": sorted(set(old["optional"]) | set(spec["optional"]))}
        CONTRACT.write_text(json.dumps(committed, indent=1, sort_keys=True) + "\n")
        print(f"{len(committed)} commands in {CONTRACT.relative_to(ROOT)}")
        return 0
    print(json.dumps(now, indent=1, sort_keys=True))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
