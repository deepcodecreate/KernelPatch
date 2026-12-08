#!/usr/bin/env python3
import functools
import multiprocessing
import os
import platform
import sys
import shutil
import subprocess
from pathlib import Path
from typing import NoReturn


__all__ = [
    "ondk_version",
    "color_print",
    "error",
    "header",
    "Paths",
    "paths",
    "run_once",
    "ensure_toolchain",
    "ensure_cargo",
    "ensure_jdk",
    "os_name",
    "arch_name",
    "is_windows",
    "EXE_EXT",
    "no_color",
    "cpu_count",
]

ondk_version = "r30.2"


def color_print(code, msg):
    if no_color:
        print(msg)
    else:
        msg = msg.replace("\n", f"\033[0m\n{code}")
        print(f"{code}{msg}\033[0m")


def error(msg) -> NoReturn:
    color_print("\033[41;39m", f"\n! {msg}\n")
    sys.exit(1)


def header(msg):
    color_print("\033[44;39m", f"\n{msg}\n")


class Paths:
    def __init__(self):
        try:
            self.sdk = Path(os.environ["ANDROID_HOME"])
        except KeyError:
            try:
                self.sdk = Path(os.environ["ANDROID_SDK_ROOT"])
            except KeyError:
                error(
                    "Please set Android SDK path to environment variable ANDROID_HOME"
                )

        self.ndk = self.sdk / "ndk" / "magisk"
        self.ndk_build = self.ndk / "ndk-build"
        self.rust_sysroot = self.ndk / "toolchains" / "rust"
        self.adb = self.sdk / "platform-tools" / "adb"
        project_root = Path(__file__).resolve().parent.parent
        self.gradlew = project_root / "app" / "gradlew"


@functools.cache
def paths() -> Paths:
    return Paths()


def run_once(func):
    @functools.wraps(func)
    def wrapper(*args, **kwargs):
        if not wrapper.has_run:
            wrapper.has_run = True
            return func(*args, **kwargs)

    wrapper.has_run = False
    return wrapper


@run_once
def ensure_toolchain():
    try:
        with open(paths().ndk / "ONDK_VERSION", "r") as ondk_ver:
            assert ondk_ver.read().strip(" \t\r\n") == ondk_version
    except:
        error('Unmatched NDK. Please install/upgrade NDK with "build.py ndk"')

    sccache = shutil.which("sccache")
    if sccache:
        try:
            subprocess.run([sccache, "--version"], check=True, capture_output=True)
        except Exception:
            sccache = None
    if not sccache:
        # A broken/foreign-arch sccache must never leak into cargo or the NDK
        for var in ("RUSTC_WRAPPER", "RUSTC_WORKSPACE_WRAPPER",
                    "CARGO_BUILD_RUSTC_WRAPPER", "NDK_CCACHE"):
            os.environ.pop(var, None)
    if sccache:
        os.environ["RUSTC_WRAPPER"] = sccache
        os.environ["NDK_CCACHE"] = sccache
        os.environ["CARGO_INCREMENTAL"] = "0"
    if ccache := shutil.which("ccache"):
        os.environ["NDK_CCACHE"] = ccache


@run_once
def ensure_cargo():
    ensure_toolchain()

    os.environ["CARGO_BUILD_RUSTFLAGS"] = f"-Z threads={min(8, cpu_count)}"
    if shutil.which("rustup"):
        os.environ["RUSTUP_TOOLCHAIN"] = str(paths().rust_sysroot)
    else:
        os.environ["PATH"] = (
            f"{paths().rust_sysroot / 'bin'}{os.pathsep}{os.environ['PATH']}"
        )
        rust_lib = str(paths().rust_sysroot / "lib")
        if os_name == "darwin":
            cur = os.environ.get("DYLD_FALLBACK_LIBRARY_PATH")
            os.environ["DYLD_FALLBACK_LIBRARY_PATH"] = (
                f"{rust_lib}{os.pathsep}{cur}" if cur else rust_lib
            )
        elif os_name == "linux":
            cur = os.environ.get("LD_LIBRARY_PATH")
            os.environ["LD_LIBRARY_PATH"] = (
                f"{rust_lib}{os.pathsep}{cur}" if cur else rust_lib
            )


@run_once
def ensure_jdk():
    if "ANDROID_STUDIO" in os.environ:
        studio = os.environ["ANDROID_STUDIO"]
        jbr = Path(studio, "jbr")
        if not jbr.exists():
            jbr = Path(studio, "Contents", "jbr", "Contents", "Home")
        if jbr.exists():
            os.environ["PATH"] = f'{jbr / "bin"}{os.pathsep}{os.environ["PATH"]}'
            os.environ["JAVA_HOME"] = str(jbr)
            os.environ["JDK_HOME"] = str(jbr)

    no_jdk = False
    try:
        proc = subprocess.run(
            "javac -version",
            stdout=subprocess.PIPE,
            stderr=subprocess.DEVNULL,
            shell=True,
        )
        output = proc.stdout.strip().decode("utf-8")
        no_jdk = proc.returncode != 0 or not output.startswith("javac 25")
    except FileNotFoundError:
        no_jdk = True

    if no_jdk:
        error(
            "Please set Android Studio's path to environment variable ANDROID_STUDIO,\n"
            + "or install JDK 25 and make sure 'javac' is available in PATH"
        )

os_name = platform.system().lower()
is_windows = False
if os_name != "linux" and os_name != "darwin":
    is_windows = True
    os_name = "windows"
raw_arch = platform.machine().lower()
arch_name = {"arm64": "aarch64", "amd64": "x86_64"}.get(raw_arch, raw_arch)
EXE_EXT = ".exe" if is_windows else ""

no_color = "NO_COLOR" in os.environ or not sys.stdout.isatty()
if is_windows and not no_color:
    try:
        import colorama

        colorama.init()
    except ImportError:
        no_color = True

if not sys.version_info >= (3, 8):
    error("Requires Python 3.8+")

cpu_count = multiprocessing.cpu_count()

if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("Usage: env.py <command> [args...]")
        sys.exit(1)
    ensure_cargo()
    ensure_jdk()
    proc = subprocess.run(sys.argv[1:])
    sys.exit(proc.returncode)
