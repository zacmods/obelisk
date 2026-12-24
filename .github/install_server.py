"""Installs a dedicated server for one mod loader the way a player would, and puts this build's jar in its mods folder.

Usage: python3 .github/install_server.py <fabric|neoforge|forge> <dir> <java>
Reads the versions from gradle.properties. Writes <dir>/start.sh, which starts the server.
"""
import glob
import json
import os
import shutil
import subprocess
import sys
import urllib.request

loader, target, java = sys.argv[1], sys.argv[2], sys.argv[3]
props = {}
with open("gradle.properties", encoding="utf-8") as f:
    for line in f:
        line = line.strip()
        if line and not line.startswith("#") and "=" in line:
            key, value = line.split("=", 1)
            props[key.strip()] = value.strip()

# TEST_* environment variables install a server for another Minecraft version than the jar was built
# against, to check that one jar covers several versions.
for key, env in [("minecraft_version", "TEST_MINECRAFT"), ("forge_minecraft_version", "TEST_MINECRAFT"),
                 ("fabric_api_version", "TEST_FABRIC_API"), ("neo_version", "TEST_NEOFORGE"),
                 ("forge_version", "TEST_FORGE")]:
    if os.environ.get(env):
        props[key] = os.environ[env]

os.makedirs(os.path.join(target, "mods"), exist_ok=True)


def download(url, path):
    print(f"Downloading {url}", flush=True)
    request = urllib.request.Request(url, headers={"User-Agent": "laser-obelisk-ci"})
    with urllib.request.urlopen(request, timeout=120) as response, open(path, "wb") as out:
        shutil.copyfileobj(response, out)


def built_jar(project):
    jars = [j for j in glob.glob(f"{project}/build/libs/*.jar") if not j.endswith(("-sources.jar", "-unobfuscated.jar"))]
    if len(jars) != 1:
        sys.exit(f"Expected one jar in {project}/build/libs, found {jars}")
    return jars[0]


def install_with(installer_url):
    download(installer_url, os.path.join(target, "installer.jar"))
    subprocess.run([java, "-jar", "installer.jar", "--installServer"], cwd=target, check=True)


mc = props["minecraft_version"]
if loader == "fabric":
    installers = json.load(urllib.request.urlopen("https://meta.fabricmc.net/v2/versions/installer", timeout=60))
    installer = next(i["version"] for i in installers if i.get("stable"))
    download(f"https://meta.fabricmc.net/v2/versions/loader/{mc}/{props['loader_version']}/{installer}/server/jar",
             os.path.join(target, "fabric-server.jar"))
    api = props["fabric_api_version"]
    download(f"https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{api}/fabric-api-{api}.jar",
             os.path.join(target, "mods", f"fabric-api-{api}.jar"))
    command = f'exec "{java}" -jar fabric-server.jar nogui'
elif loader == "neoforge":
    neo = props["neo_version"]
    install_with(f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{neo}/neoforge-{neo}-installer.jar")
    command = None
else:
    full = f"{props['forge_minecraft_version']}-{props['forge_version']}"
    install_with(f"https://maven.minecraftforge.net/net/minecraftforge/forge/{full}/forge-{full}-installer.jar")
    command = None

if command is None:
    # The installers write run.sh (or, for some Forge versions, a runnable shim jar).
    if os.path.exists(os.path.join(target, "run.sh")):
        command = f'export PATH="{os.path.dirname(java)}:$PATH"; exec bash run.sh nogui'
    else:
        shims = glob.glob(os.path.join(target, "*shim*.jar")) or glob.glob(os.path.join(target, f"{loader}-*.jar"))
        shims = [s for s in shims if "installer" not in s]
        if not shims:
            sys.exit(f"Don't know how to start this server: {os.listdir(target)}")
        command = f'exec "{java}" -jar "{os.path.basename(shims[0])}" nogui'

jar = built_jar(loader)
shutil.copy(jar, os.path.join(target, "mods"))
print(f"Put {jar} in {target}/mods", flush=True)

with open(os.path.join(target, "eula.txt"), "w") as f:
    f.write("eula=true\n")
with open(os.path.join(target, "server.properties"), "w") as f:
    f.write("online-mode=false\npause-when-empty-seconds=-1\nenable-rcon=true\nrcon.password=boottest\n")
with open(os.path.join(target, "start.sh"), "w") as f:
    f.write("#!/bin/bash\ncd \"$(dirname \"$0\")\"\n" + command + "\n")
os.chmod(os.path.join(target, "start.sh"), 0o755)
print(f"Start command: {command}")
