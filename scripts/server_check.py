"""Headless dedicated-server load check for one layer.

Usage: python scripts/server_check.py <layer> [<layer> ...]      e.g. neoforge-1.21.1 forge-26.2
       python scripts/server_check.py all

Starts `gradlew runServer` with BARELYCRAFTING_SELFTEST set (so the mod's own generator self test runs once the server is up) in the layer with eula accepted and the layer's registered test port (8730-8733), waits for the
server's "Done" line, checks that the log names the mod and has no mod-loading errors, then stops the server. Prints
`SERVER PASS <layer>` or `SERVER FAIL <layer>: why`. Needs no display.
"""
import os
import re
import subprocess
import sys
import threading
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PORTS = {
    "neoforge-26.2": 8730, "forge-26.2": 8731, "neoforge-26.3": 8732, "forge-26.3": 8733, "neoforge-26.1.2": 8620, "forge-26.1.2": 8621, "neoforge-26.4": 8622, "forge-26.4": 8623,
}
TIMEOUT = 420
# The server script the ModJS check runs: it uses every kind of call of the BarelyCrafting global.
MODJS_SCRIPT = """BarelyCrafting.reset();
BarelyCrafting.denyResult('minecraft:torch');
BarelyCrafting.denyRecipe('minecraft:barrel');
BarelyCrafting.onBeforeCraft(e => { if (String(e.player()) == 'scripted' && String(e.result()) == 'minecraft:stick') e.cancel(); });
BarelyCrafting.onButton(e => { if (String(e.player()) == 'scripted' && String(e.button()) == 'clear') e.cancel(); });
BarelyCrafting.onCrafted(e => { if (String(e.player()) == 'scripted') BarelyCrafting.denyResult('minecraft:marker_' + e.station().x()); });
"""
# Real load problems: the loader could not load a mod, or an error names this mod. Netty and log4j probe lines about native
# transports on the wrong OS ("Only supported on Linux") are normal noise on Windows and are ignored.
ERROR_WORDS = re.compile(r"(ModLoadingException|Failed to load mod|Encountered an unexpected exception|FATAL)")
OWN_ERROR = re.compile(r"barelycrafting.*(Exception|Error)|(Exception|Error).*com\.itmecasey\.barelycrafting", re.IGNORECASE)


def check(layer):
    folder = ROOT / layer
    run = folder / "run"
    run.mkdir(exist_ok=True)
    (run / "eula.txt").write_text("eula=true\n")
    (run / "server.properties").write_text(
        f"server-port={PORTS[layer]}\nonline-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\n"
        "motd=BarelyCrafting server check\nmax-tick-time=-1\n")
    log = []
    env = dict(os.environ, BARELYCRAFTING_SELFTEST="1")
    # BARELYCRAFTING_MODJS_JAR_<LAYER> (for example BARELYCRAFTING_MODJS_JAR_NEOFORGE_26_2) loads a real ModJS jar and a script
    # that the self test then checks (the global exists, a script rule and a script listener act on a real craft).
    modjs = os.environ.get("BARELYCRAFTING_MODJS_JAR_" + layer.upper().replace("-", "_").replace(".", "_"), "")
    extra = []
    scripts = run / "modjs" / "server_scripts"
    marker = scripts / "barelycrafting_selftest.js"
    if modjs:
        scripts.mkdir(parents=True, exist_ok=True)
        marker.write_text(MODJS_SCRIPT, encoding="utf-8")
        extra = ["-PmodjsJar=" + modjs]
        env["BARELYCRAFTING_MODJS"] = "1"
    elif marker.exists():
        marker.unlink()
    # A local Core jar, while the API Barely Crafting needs is not published yet.
    if os.environ.get("CORE_V2_API_JAR"):
        extra = extra + ["-PcoreV2ApiJar=" + os.environ["CORE_V2_API_JAR"]]
    # Every Gradle build on this PC goes through the slot wrapper (at most two at a time).
    proc = subprocess.Popen(["C:\\Program Files\\Git\\usr\\bin\\bash.exe", (__import__("os").path.expanduser("~").replace("\\", "/") + '/.claude/tools/gradle-slot.sh'), "./gradlew",
                             "runServer", "--no-daemon", "-q", "-PdevTools"] + extra, cwd=folder, env=env,
                            stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace")

    def pump():
        for line in proc.stdout:
            log.append(line.rstrip())

    t = threading.Thread(target=pump, daemon=True)
    t.start()
    start = time.time()
    done = False
    while time.time() - start < TIMEOUT and proc.poll() is None:
        if log and "slots busy" in log[-1]:
            start = time.time()  # waiting for a Gradle slot is not the server's time
        if any(re.search(r"Done \(|For help, type", l) for l in log):
            done = True
            break
        time.sleep(1)
    for _ in range(40):
        if any('SELFTEST DONE' in l for l in log):
            break
        time.sleep(1)
    time.sleep(2)
    subprocess.run(["taskkill", "/T", "/F", "/PID", str(proc.pid)], capture_output=True)
    # The server and Gradle's wrapper can outlive the wrapper script's tree: stop whatever still runs from this layer's folder.
    left = subprocess.run(["powershell", "-NoProfile", "-Command",
                           "Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | Where-Object { $_.CommandLine -and "
                           "$_.CommandLine.Replace('/', '\\').Contains($env:BC_LAYER + '\\') } | ForEach-Object { $_.ProcessId }"],
                          capture_output=True, text=True, env=dict(os.environ, BC_LAYER=str(folder))).stdout.split()
    for pid in left:
        subprocess.run(["taskkill", "/T", "/F", "/PID", pid], capture_output=True)
    t.join(timeout=5)
    out = "\n".join(log)
    (run / "server_check.log").write_text(out, encoding="utf-8")
    mod_seen = bool(re.search(r"mod:barelycrafting|\(barelycrafting\)|Loading mod barelycrafting|\[BarelyCrafting/\]", out))
    errors = [l for l in log if ERROR_WORDS.search(l) or OWN_ERROR.search(l)]
    if not done:
        return f"SERVER FAIL {layer}: server never reported Done (see {run / 'server_check.log'})"
    if not mod_seen:
        return f"SERVER FAIL {layer}: log never lists the barelycrafting mod as loaded"
    if errors:
        return f"SERVER FAIL {layer}: {errors[0]}"
    passes = len(re.findall(r"SELFTEST PASS", out))
    if not re.search(r"SELFTEST DONE failures=0", out) or passes == 0:
        bad = [l for l in log if "SELFTEST FAIL" in l or "SELFTEST error" in l]
        return f"SERVER FAIL {layer}: self test did not finish clean (passes={passes}) {bad[:2]}"
    return f"SERVER PASS {layer} (port {PORTS[layer]}, {passes} self-test checks, {int(time.time() - start)}s)"


if __name__ == "__main__":
    layers = sys.argv[1:]
    if layers == ["all"] or not layers:
        layers = list(PORTS)
    bad = 0
    for layer in layers:
        result = check(layer)
        print(result, flush=True)
        bad += result.startswith("SERVER FAIL")
    sys.exit(1 if bad else 0)
