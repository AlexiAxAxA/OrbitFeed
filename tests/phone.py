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
adb("install","dist/OrbitFeed-1.1.apk")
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
trigger="Button refresh requested"
done="Button refresh finished"
time.sleep(1)
capture("before")
active="io.github.alexiaxaxa.orbitfeed:id/xlist"
x,y=find(active)
tree=adb("exec-out","uiautomator","dump","/dev/tty")
assert b":id/xadd" not in tree and b":id/xupdated" not in tree and b":id/xloading" not in tree
adb("shell","input","swipe",x,y-65,x,y+65,2800)
time.sleep(1)
assert trigger not in logs()
rx,ry=find("Refresh posts")
adb("shell","input","tap",rx,ry)
time.sleep(.26)
capture("edge")
adb("shell","input","tap",rx,ry)
for _ in range(32):
    if done in logs():
        break
    time.sleep(1)
time.sleep(1)
capture("after")
print(logs())
assert logs().count(trigger)==1 and logs().count(done)==1
assert "Feed committed" in logs().split(trigger)[-1] or "Feed unavailable" in logs().split(trigger)[-1]
tree=adb("exec-out","uiautomator","dump","/dev/tty")
assert b":id/xloading" not in tree and b":id/xauthor" in tree
# Edit through the app now that the widget has a dedicated refresh button.
adb("shell","am","start","-W","-n","io.github.alexiaxaxa.orbitfeed/.Studio")
tap("Edit accounts")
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
assert b":id/xcurrent" in tree and b":id/xall" not in tree and b"Choose account" not in tree, tree[:4500]

# Offline refresh in the disposable emulator must keep the last posts and clear the loader.
assert b":id/xauthor" in tree
try:
    adb("shell","svc","wifi","disable")
    adb("shell","svc","data","disable")
    time.sleep(2)
    tap("Refresh posts")
    for _ in range(31):
        if logs().count(done)>=2:
            break
        time.sleep(1)
    time.sleep(1)
    capture("offline")
    print(logs())
    assert logs().count(trigger)==2 and logs().count(done)==2
    tree=adb("exec-out","uiautomator","dump","/dev/tty")
    assert b":id/xloading" not in tree and b":id/xauthor" in tree
finally:
    adb("shell","svc","data","enable")
    adb("shell","svc","wifi","enable")
