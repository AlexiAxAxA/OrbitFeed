"""Offline release build with the installed Android SDK and JDK."""
import os, secrets, shutil, subprocess
from pathlib import Path
from tempfile import TemporaryDirectory

root = Path(__file__).resolve().parent
os.chdir(root)
sdk = Path(os.environ["ANDROID_HOME"])
jdk = Path(os.environ["JAVA_HOME"]) / "bin"
tools = sdk / "build-tools" / os.environ.get("BUILD_TOOLS", "36.0.0")
jar = sdk / "platforms" / os.environ.get("ANDROID_PLATFORM", "android-36") / "android.jar"
suffix = ".exe" if os.name == "nt" else ""

def run(*args):
    subprocess.run([str(x) for x in args], check=True)

def java(tool):
    return jdk / (tool + suffix)

with TemporaryDirectory() as td:
    tmp = Path(td)
    for name in ("gen", "classes", "dex"):
        (tmp/name).mkdir()
    aapt = tools / ("aapt2"+suffix)
    run(aapt, "compile", "--dir", "res", "-o", tmp/"res.zip")
    run(aapt, "link", "-I", jar, "--manifest", "AndroidManifest.xml", "--java", tmp/"gen", "-o", tmp/"raw.apk", tmp/"res.zip")
    run(java("javac"), "-encoding", "UTF-8", "--release", "8", "-cp", jar, "-d", tmp/"classes",
        *Path("src").glob("*.java"), *tmp.glob("gen/**/*.java"))
    run(java("jar"), "cf", tmp/"app.jar", "-C", tmp/"classes", ".")
    cp = os.pathsep.join(map(str, [tmp/"app.jar", jar, tmp/"classes"]))
    run(java("javac"), "-encoding", "UTF-8", "-cp", cp, "-d", tmp/"classes", "tests/CoreTest.java")
    run(java("java"), "-cp", cp, "io.github.alexiaxaxa.orbitfeed.CoreTest")
    run(java("java"), "-cp", tools/"lib/d8.jar", "com.android.tools.r8.D8", "--min-api", "28",
        "--lib", jar, "--output", tmp/"dex", tmp/"app.jar")
    run(java("jar"), "uf", tmp/"raw.apk", "-C", tmp/"dex", "classes.dex")
    align = tools / ("zipalign"+suffix)
    run(align, "-f", "4", tmp/"raw.apk", tmp/"aligned.apk")
    keys = root/".signing"
    keys.mkdir(mode=0o700, exist_ok=True)
    store, password = keys/"orbit.p12", keys/"password"
    if not store.exists():
        with password.open("x") as f:
            f.write(secrets.token_hex(24))
        password.chmod(0o600)
        run(java("keytool"), "-genkeypair", "-alias", "orbit", "-keystore", store, "-storetype", "PKCS12",
            "-storepass:file", password, "-keyalg", "RSA", "-keysize", "3072", "-validity", "10000", "-dname", "CN=OrbitFeed")
    signer = [java("java"), "-jar", tools/"lib/apksigner.jar"]
    result = tmp/"OrbitFeed.apk"
    run(*signer, "sign", "--ks", store, "--ks-pass", "file:"+str(password), "--out", result, tmp/"aligned.apk")
    run(*signer, "verify", "--verbose", result)
    run(align, "-c", "4", result)
    Path("dist").mkdir(exist_ok=True)
    shutil.copyfile(result, "dist/OrbitFeed-1.0.0.apk")
