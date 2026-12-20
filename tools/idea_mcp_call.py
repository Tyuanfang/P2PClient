"""Call an IDEA MCP tool with JSON args read from a UTF-8 file.

Usage: python idea_mcp_call.py <toolname> <args.json> [outdir]
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import idea_mcp

if __name__ == "__main__":
    name = sys.argv[1]
    with open(sys.argv[2], "r", encoding="utf-8-sig") as fh:
        args = json.load(fh)
    outdir = sys.argv[3] if len(sys.argv) > 3 else None
    m = idea_mcp.Mcp()
    print(idea_mcp.render(m.call(name, args), outdir, name))
