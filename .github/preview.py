import os, re, subprocess, time

def adb(*a):
    return subprocess.run(["adb", *a], capture_output=True).stdout

def shot(name):
    time.sleep(2)
    open("shots/%s.png" % name, "wb").write(adb("exec-out", "screencap", "-p"))

def tap(*labels):
    for _ in range(8):
        adb("shell", "uiautomator", "dump", "/sdcard/u.xml")
        xml = adb("shell", "cat", "/sdcard/u.xml").decode("utf-8", "replace")
        for node in re.findall(r"<node [^>]*>", xml):
            values = re.findall(r'(?:text|content-desc)="([^"]*)"', node)
            if any(l.lower() == v.lower() for l in labels for v in values):
                x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node).groups())
                adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
                time.sleep(1.5)
                return True
        time.sleep(1.5)
    log.write("не нашёл: %s\n" % (labels,))
    return False

os.makedirs("shots", exist_ok=True)
log = open("shots/log.txt", "w")
subprocess.run(["adb", "install", "-r", "app/build/outputs/apk/debug/app-debug.apk"], check=True)
adb("logcat", "-c")
start = lambda: adb("shell", "am", "start", "-W", "-n", "dev.agentsphone/.MainActivity")
start(); shot("1-first")
adb("shell", "appops", "set", "dev.agentsphone", "SYSTEM_ALERT_WINDOW", "allow")
adb("shell", "pm", "grant", "dev.agentsphone", "android.permission.POST_NOTIFICATIONS")
adb("shell", "am", "force-stop", "dev.agentsphone"); start()
tap("Gemini")
tap("API-ключ Gemini"); adb("shell", "input", "text", "fake-key-for-test"); adb("shell", "input", "keyevent", "111")
tap("Сохранить"); time.sleep(3); shot("2-ready")
adb("shell", "input", "swipe", "500", "2000", "500", "500"); shot("3-bottom")
adb("shell", "input", "swipe", "500", "600", "500", "2200"); time.sleep(1)
tap("Запустить"); tap("Start now", "Start"); shot("4-bubble")
adb("shell", "input", "tap", "97", "625"); shot("5-panel")
tap("Смотреть за экраном"); tap("Свернуть"); shot("6-watching")
start()
for i in range(6):
    adb("shell", "input", "swipe", "500", "1800", "500", "700"); time.sleep(1)
    adb("shell", "input", "swipe", "500", "700", "500", "1800"); time.sleep(1)
time.sleep(6); shot("7-after-clip")
log.write(adb("logcat", "-d", "-s", "AndroidRuntime:E").decode("utf-8", "replace"))
