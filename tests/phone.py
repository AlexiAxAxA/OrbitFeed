"""UI checks for a clean, disposable Android emulator."""
from pathlib import Path
import subprocess
import re
import time
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(["adb", *map(str, args)])

def capture(name):
    Path("dist", name+".png").write_bytes(adb("exec-out", "screencap", "-p"))

def find(label):
    for _ in range(5):
        dump = adb("exec-out", "uiautomator", "dump", "/dev/tty")
        if b"</hierarchy>" not in dump:
            continue
        tree = ET.fromstring(dump.split(b"</hierarchy>")[0]+b"</hierarchy>")
        for node in tree.iter("node"):
            if node.get("text")==label or node.get("content-desc")==label or (
                    label=="second author" and "@NASAWebb" in node.get("text","")):
                x,y,r,b=map(int,re.findall(r"\d+",node.get("bounds")))
                return (x+r)//2,(y+b)//2
    capture("unexpected")
    raise AssertionError(label)

def tap(label):
    adb("shell","input","tap",*find(label))
    time.sleep(.5)

adb("install","dist/OrbitFeed-1.1.0.apk")
adb("shell","am","start","-W","-n","io.github.alexiaxaxa.orbitfeed/.Studio")
tap("＋ Create a feed")
for handle in ("NASA","NASAWebb"):
    tap("@handle or X profile URL")
    adb("shell","input","text",handle)
    tap("Add author")
    find("@"+handle)
if "mInputShown=true" in adb("shell","dumpsys","input_method").decode():
    adb("shell","input","keyevent","KEYCODE_BACK")
    time.sleep(1)
tap("LOAD")
time.sleep(14)
tap("Accounts ▾")
find("All accounts")
capture("picker")
tap("second author")
find("Accounts ▾")
capture("feed")
tap("Accounts ▾")
tap("All accounts")
find("Accounts ▾")
capture("combined")
