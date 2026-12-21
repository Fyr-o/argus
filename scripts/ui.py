#!/usr/bin/env python3
"""Petits outils pour piloter l'émulateur : toucher un bouton par son id ou son texte."""
import re
import subprocess
import sys
import time


def adb(*args, check=True):
    return subprocess.run(["adb", *args], capture_output=True, text=True, check=check).stdout


def dump():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False)
    return adb("shell", "cat", "/sdcard/ui.xml", check=False)


def find(xml, key, value):
    for node in re.findall(r"<node [^>]*>", xml):
        attr = re.search(key + r'="([^"]*)"', node)
        if attr and (attr.group(1) == value or attr.group(1).endswith(":id/" + value)):
            b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
            if b:
                x1, y1, x2, y2 = map(int, b.groups())
                return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def tap(kind, value, tries=5):
    key = "resource-id" if kind == "id" else "text"
    for _ in range(tries):
        pos = find(dump(), key, value)
        if pos:
            adb("shell", "input", "tap", str(pos[0]), str(pos[1]))
            print(f"tap {kind}={value} at {pos}")
            return True
        time.sleep(2)
    print(f"introuvable : {kind}={value}")
    return False


def nmea(lat, lon, knots):
    """Phrase $GPRMC avec la vitesse, pour que l'émulateur fournisse une vitesse GPS."""
    t = time.gmtime()
    hhmmss = time.strftime("%H%M%S", t)
    ddmmyy = time.strftime("%d%m%y", t)
    la = f"{int(abs(lat)):02d}{(abs(lat) % 1) * 60:07.4f}"
    lo = f"{int(abs(lon)):03d}{(abs(lon) % 1) * 60:07.4f}"
    body = (f"GPRMC,{hhmmss}.00,A,{la},{'N' if lat >= 0 else 'S'},{lo},{'E' if lon >= 0 else 'W'},"
            f"{knots:.1f},0.0,{ddmmyy},,,A")
    cs = 0
    for c in body:
        cs ^= ord(c)
    return f"${body}*{cs:02X}"


def drive(seconds, lat=48.8566, lon=2.3522, kmh=80):
    """Simule un trajet vers le nord à vitesse constante, une position par seconde."""
    step = kmh / 3.6 / 111_320.0
    for i in range(seconds):
        adb("emu", "geo", "nmea", nmea(lat + i * step, lon, kmh / 1.852), check=False)
        time.sleep(1)


if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "tap":
        sys.exit(0 if tap(sys.argv[2], sys.argv[3]) else 1)
    if cmd == "drive":
        drive(int(sys.argv[2]))
