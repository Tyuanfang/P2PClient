"""Tiny IDEA MCP (SSE) client.
Usage:
  python idea_mcp.py list
  python idea_mcp.py schema <toolname> [...]
  python idea_mcp.py call <toolname> '<json args>' [outdir]
Prints text results; if outdir given, writes image content parts to files and prints paths.
"""
import sys, json, threading, time, urllib.parse, http.client, queue, os, base64

HOST, PORT = "127.0.0.1", 64342
HEAD = {"IJ_MCP_SERVER_PROJECT_PATH": "E:/mods_for_mc/p2pc/p2pc-next", "Accept": "text/event-stream"}

class Mcp:
    def __init__(self):
        self.msgs = queue.Queue()
        self.endpoint = {}
        self.next_id = 1
        threading.Thread(target=self._reader, daemon=True).start()
        for _ in range(200):
            if "url" in self.endpoint: break
            time.sleep(0.05)
        if "url" not in self.endpoint:
            raise SystemExit("no endpoint from SSE")
        self.url = urllib.parse.urlparse(self.endpoint["url"])
        self.conn = http.client.HTTPConnection(HOST, PORT, timeout=60)
        self.request("initialize", {"protocolVersion": "2024-11-05", "capabilities": {}, "clientInfo": {"name": "dsh-test", "version": "0.1"}})
        self._notify("notifications/initialized")

    def _reader(self):
        conn = http.client.HTTPConnection(HOST, PORT, timeout=1800)
        conn.request("GET", "/sse", headers=HEAD)
        resp = conn.getresponse()
        cur = None
        while True:
            line = resp.readline()
            if not line: return
            text = line.decode("utf-8", "replace").rstrip("\r\n")
            if text.startswith("event:"): cur = text.split(":", 1)[1].strip()
            elif text.startswith("data:"):
                data = text.split(":", 1)[1].strip()
                if cur == "endpoint": self.endpoint["url"] = data
                else: self.msgs.put(data)

    def _post(self, obj):
        body = json.dumps(obj).encode()
        self.conn.request("POST", self.url.path + ("?" + self.url.query if self.url.query else ""), body,
                          {"Content-Type": "application/json", "IJ_MCP_SERVER_PROJECT_PATH": "E:/mods_for_mc/p2pc/p2pc-next"})
        r = self.conn.getresponse(); r.read()

    def _notify(self, method, params=None):
        o = {"jsonrpc": "2.0", "method": method}
        if params is not None: o["params"] = params
        self._post(o)

    def request(self, method, params, timeout=1800):
        mid = self.next_id; self.next_id += 1
        self._post({"jsonrpc": "2.0", "id": mid, "method": method, "params": params})
        end = time.time() + timeout
        while time.time() < end:
            try: m = self.msgs.get(timeout=0.5)
            except queue.Empty: continue
            d = json.loads(m)
            if d.get("id") == mid:
                return d
        raise TimeoutError(method)

    def call(self, name, args, timeout=1800):
        r = self.request("tools/call", {"name": name, "arguments": args}, timeout)
        if "error" in r: raise RuntimeError(json.dumps(r["error"]))
        return r["result"]

def render(result, outdir=None, tag="out"):
    outs = []
    for i, part in enumerate(result.get("content", [])):
        if part.get("type") == "image":
            if outdir:
                os.makedirs(outdir, exist_ok=True)
                ext = ".png" if "png" in part.get("mimeType", "") else ".img"
                p = os.path.join(outdir, f"{tag}_{i}{ext}")
                open(p, "wb").write(base64.b64decode(part["data"]))
                outs.append("[image saved] " + p)
            else:
                outs.append(f"[image {part.get('mimeType')} {len(part.get('data',''))} b64]")
        elif part.get("type") == "text":
            outs.append(part.get("text", ""))
        else:
            outs.append(json.dumps(part)[:2000])
    return "\n".join(outs)

if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else "list"
    m = Mcp()
    if mode == "list":
        r = m.request("tools/list", {})
        for t in r["result"]["tools"]: print(t["name"])
    elif mode == "schema":
        r = m.request("tools/list", {})
        want = set(sys.argv[2:])
        for t in r["result"]["tools"]:
            if t["name"] in want: print(json.dumps(t, ensure_ascii=False, indent=1))
    elif mode == "call":
        name = sys.argv[2]; args = json.loads(sys.argv[3]) if len(sys.argv) > 3 else {}
        outdir = sys.argv[4] if len(sys.argv) > 4 else None
        res = m.call(name, args)
        print(render(res, outdir, name))
