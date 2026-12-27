#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Скачивает закреплённые jar в lib/ и проверяет суммы (Maven Central).

    python tools/fetch_libs.py               # скачать и проверить по tools/libs.lock
    python tools/fetch_libs.py --update-lock # скачать, записать libs.lock
"""
import hashlib
import json
import os
import sys
import urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
LIB = os.path.normpath(os.path.join(HERE, "..", "lib"))
LOCK = os.path.join(HERE, "libs.lock")
BASE = "https://repo1.maven.org/maven2"

GDX = "com/badlogicgames/gdx"
LWJGL = "org/lwjgl"
HID4JAVA = "org/hid4java"
JNA = "net/java/dev/jna"
ARTIFACTS = [
    (GDX, "gdx", "1.14.2", None),
    (GDX, "gdx-jnigen-loader", "2.5.2", None),
    (GDX, "gdx-backend-lwjgl3", "1.14.2", None),
    (GDX, "gdx-platform", "1.14.2", "natives-desktop"),
    (LWJGL, "lwjgl", "3.3.3", None),
    (LWJGL, "lwjgl", "3.3.3", "natives-windows"),
    (LWJGL, "lwjgl", "3.3.3", "natives-macos-arm64"),
    (LWJGL, "lwjgl-glfw", "3.3.3", None),
    (LWJGL, "lwjgl-glfw", "3.3.3", "natives-windows"),
    (LWJGL, "lwjgl-glfw", "3.3.3", "natives-macos-arm64"),
    (LWJGL, "lwjgl-opengl", "3.3.3", None),
    (LWJGL, "lwjgl-opengl", "3.3.3", "natives-windows"),
    (LWJGL, "lwjgl-opengl", "3.3.3", "natives-macos-arm64"),
    (LWJGL, "lwjgl-openal", "3.3.3", None),
    (HID4JAVA, "hid4java", "0.8.0", None),
    (JNA, "jna", "5.14.0", None),
]
LICENSES = [
    ("LICENSE-libGDX-Apache-2.0.txt", "https://raw.githubusercontent.com/libgdx/libgdx/1.14.2/LICENSE"),
    ("LICENSE-LWJGL-BSD-3-Clause.txt", "https://raw.githubusercontent.com/LWJGL/lwjgl3/3.3.3/LICENSE.md"),
    ("LICENSE-hid4java-MIT.txt", "https://raw.githubusercontent.com/gary-rowe/hid4java/master/LICENSE"),
    ("LICENSE-hidapi-BSD-3-Clause.txt", "https://raw.githubusercontent.com/libusb/hidapi/master/LICENSE-bsd.txt"),
]


def fetch(url):
    with urllib.request.urlopen(url, timeout=60) as response:
        return response.read()


def main():
    os.makedirs(LIB, exist_ok=True)
    lock = {}
    if os.path.exists(LOCK):
        with open(LOCK, "r", encoding="utf-8") as handle:
            lock = json.load(handle)
    new_lock = {}
    for group, artifact, version, classifier in ARTIFACTS:
        name = "%s-%s%s.jar" % (artifact, version, "-" + classifier if classifier else "")
        url = "%s/%s/%s/%s/%s" % (BASE, group, artifact, version, name)
        print(name)
        data = fetch(url)
        expected_sha1 = fetch(url + ".sha1").decode("ascii").strip().split()[-1]
        if hashlib.sha1(data).hexdigest() != expected_sha1:
            raise SystemExit("SHA1 mismatch for %s" % name)
        sha256 = hashlib.sha256(data).hexdigest()
        if name in lock and lock[name] != sha256:
            raise SystemExit("libs.lock mismatch for %s" % name)
        new_lock[name] = sha256
        with open(os.path.join(LIB, name), "wb") as handle:
            handle.write(data)
    for name, url in LICENSES:
        target = os.path.join(LIB, name)
        if not os.path.exists(target):
            try:
                with open(target, "wb") as handle:
                    handle.write(fetch(url))
                print("license:", name)
            except Exception as error:
                print("LICENSE %s not downloaded (%s) - create it manually" % (name, error))
    with open(LOCK, "w", encoding="utf-8") as handle:
        json.dump(new_lock, handle, indent=2, sort_keys=True)
        handle.write("\n")
    print("OK: %d jars in %s" % (len(ARTIFACTS), LIB))


if __name__ == "__main__":
    main()
