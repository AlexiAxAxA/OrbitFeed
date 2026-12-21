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
            if (label=="confirm pin" and node.get("clickable")=="true" and node.get("text","").lower() in ("add automatically","add to home screen","add","create widget") and node.get("package")!="io.github.alexiaxaxa.orbitfeed") or node.get("text")==label or node.get("content-desc")==label or node.get("resource-id")==label or (
                    label=="second author" and "Webb" in node.get("text","") and "@" not in node.get("text","")):
                x,y,r,b=map(int,re.findall(r"\d+",node.get("bounds")))
                return (x+r)//2,(y+b)//2
    capture("unexpected")
    print(dump.decode()[:16000])
    print(adb("logcat","-d","-s","OrbitFeed:I","RemoteViews","*:S").decode()[-3000:])
    raise AssertionError(label)

def tap(label):
    adb("shell","input","tap",*find(label))
    time.sleep(.65)

adb("shell","settings","put","global","animator_duration_scale","1")
adb("install","dist/OrbitFeed-1.apk")
adb("shell","am","start","-W","-n","io.github.alexiaxaxa.orbitfeed/.Studio")
time.sleep(2)
tap("＋ Create a feed")
if "＋ Create a feed" in adb("exec-out","uiautomator","dump","/dev/tty").decode() and "X accounts" not in adb("exec-out","uiautomator","dump","/dev/tty").decode():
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
for _ in range(2):
    if b"No recent data" not in adb("exec-out","uiautomator","dump","/dev/tty"):
        break
    tap("io.github.alexiaxaxa.orbitfeed:id/xupdated")
    time.sleep(18)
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

# Hold the drag long enough to inspect the loader before release.
x,y=find("io.github.alexiaxaxa.orbitfeed:id/xlist")
adb("shell","input","swipe",x,y-95,x,y+90,290)
time.sleep(.7)
def released():
    return adb("logcat","-d","-s","OrbitFeed:I","*:S").count(b"Pull released")
assert released()==0
drag=subprocess.Popen(["adb","shell","input","swipe",str(x),str(y-95),str(x),str(y+90),"4900"])
time.sleep(4.05)
assert released()==0
capture("pull")
assert drag.wait()==0
time.sleep(2)
assert released()==1
find("Accounts ▾")

adb("shell","input","swipe",12,530,12,120,350)
tap("Add to home screen")
capture("pin")
tap("confirm pin")
time.sleep(2)
adb("shell","input","keyevent","KEYCODE_HOME")
time.sleep(2)
try:
    find("Choose account")
except AssertionError:
    adb("shell","input","swipe",290,540,30,540,300)
    find("Choose account")
time.sleep(2)
capture("widget")
tap("Choose account")
picker="io.github.alexiaxaxa.orbitfeed:id/xpick1"
find(picker)
time.sleep(2)
capture("widget-picker")
tap(picker)
find("Choose account")
time.sleep(1)
capture("widget-selected")
tap("All accounts")
capture("switched")
def logs():
    return adb("logcat","-d","-s","OrbitFeed:I","*:S").decode()
trigger="Slow pull requested a refresh"
time.sleep(3)
capture("before")
active="io.github.alexiaxaxa.orbitfeed:id/xpullList"
x,y=find(active)
assert trigger not in logs()
adb("shell","input","swipe",x,y-80,x,y+85,330)
time.sleep(3)
capture("quick")
print(logs())
assert trigger not in logs()
legacy=adb("shell","getprop","ro.build.version.sdk").strip()==b"30"
if legacy and "Batched rows: regular feed" in logs():
    # Android 11 may load both markers together. Only the plain list is safe.
    x,y=find("io.github.alexiaxaxa.orbitfeed:id/xlist")
    adb("shell","input","swipe",x,y-70,x,y+67,3900)
    time.sleep(3)
    capture("fallback")
    assert trigger not in logs()
    tree=adb("exec-out","uiautomator","dump","/dev/tty")
    assert b":id/xedge" not in tree and b":id/xauthor" in tree and b":id/xpullList" not in tree
else:
    x,y=find(active)
    drag=subprocess.Popen(["adb","shell","input","swipe",str(x),str(y-70),str(x),str(y+67),"3900"])
    time.sleep(2.85)
    capture("edge")
    assert drag.wait()==0
    time.sleep(.4)
    print(logs())
    assert trigger in logs()
    for i in range(45):
        if "Feed committed" in logs().split(trigger)[-1]:
            break
        time.sleep(1)
    time.sleep(3)
    capture("after")
    assert b":id/xedge" not in adb("exec-out","uiautomator","dump","/dev/tty")
    print(logs())
    assert logs().count(trigger)==1 and "Feed committed" in logs().split(trigger)[-1]

# Narrow this same pinned feed to one person. The author stays, the filter disappears.
tap("Add author")
tap("Remove @NASAWebb")
tap("SAVE")
time.sleep(2)
adb("shell","input","keyevent","KEYCODE_HOME")
time.sleep(5)
try:
    find("io.github.alexiaxaxa.orbitfeed:id/xcurrent")
except AssertionError:
    adb("shell","input","swipe",290,540,30,540,300)
    find("io.github.alexiaxaxa.orbitfeed:id/xcurrent")
time.sleep(2)
capture("single")
tree=adb("exec-out","uiautomator","dump","/dev/tty")
assert b":id/xcurrent" in tree and b":id/xall" not in tree and b"Choose account" not in tree
