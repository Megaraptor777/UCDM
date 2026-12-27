"""Cliente mínimo do Blockbench MCP (http://localhost:3000/bb-mcp)."""
import json, urllib.request

URL = "http://localhost:3000/bb-mcp"
_sessao = None


def _post(corpo):
    h = {"Content-Type": "application/json", "Accept": "application/json, text/event-stream"}
    if _sessao: h["Mcp-Session-Id"] = _sessao
    r = urllib.request.urlopen(urllib.request.Request(URL, json.dumps(corpo).encode(), h), timeout=110)
    t = r.read().decode("utf-8")
    if t.lstrip().startswith("{"): return json.loads(t), r.headers.get("Mcp-Session-Id")
    saida = None
    for linha in t.splitlines():
        if linha.startswith("data:"):
            d = json.loads(linha[5:])
            if "id" in d: saida = d
    return saida, r.headers.get("Mcp-Session-Id")


def chamar(ferramenta, **args):
    global _sessao
    if not _sessao:
        _, _sessao = _post({"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {
            "protocolVersion": "2025-03-26", "capabilities": {}, "clientInfo": {"name": "mcp-client", "version": "1"}}})
        _post({"jsonrpc": "2.0", "method": "notifications/initialized"})
    r, _ = _post({"jsonrpc": "2.0", "id": 2, "method": "tools/call", "params": {"name": ferramenta, "arguments": args}})
    if "error" in r: raise RuntimeError(str(r["error"])[:2000])
    texto = "\n".join(c.get("text", "") for c in r["result"].get("content", []))
    if r["result"].get("isError"): raise RuntimeError(texto[:2000])
    return texto


def js(codigo):
    t = chamar("risky_eval", code=codigo)
    try: return json.loads(t)
    except ValueError: return t
