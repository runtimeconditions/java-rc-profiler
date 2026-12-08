"""Builds cases.json for the spike: every conformance case with its packages as directories and as jars, plus a
jar identity mismatch and a rejected workload. The expected result of each is the JVM CLI's, run on the same files."""
import base64, json, os, re, subprocess, sys, tempfile, zipfile

java, jar, resources, output = sys.argv[1:5]
CASES = [
    ("owned", "owned-kind-interface"), ("additive", "additive-field,additive-field-dependency"),
    ("transitive", "transitive-closure,transitive-closure-middle,transitive-closure-leaf"),
    ("alternatives", "object-alternatives"), ("union", "heterogeneous-union"), ("collections", "collections-and-maps"),
    ("recursive", "recursive-reference"), ("scoped", "scoped-domains-collisions"), ("names", "source-name-preservation"),
    ("dependencyonly", "dependency-schema-only,dependency-schema-only-dependency"), ("static-enum", "scoped-domains-collisions"),
]

def files_under(root, prefix):
    out = {}
    for base, _, names in os.walk(root):
        for n in sorted(names):
            full = os.path.join(base, n)
            out[prefix + "/" + os.path.relpath(full, root)] = open(full, "rb").read()
    return out

def package_jar(directory, version=None):
    text = open(os.path.join(directory, "runtimeconditions/runtimeconditions.bindings.yaml")).read()
    block = text.split("\npackage:\n", 1)[1]
    group, artifact = re.search(r"^  coordinate: (\S+)", block, re.M).group(1).split(":")
    version = version or re.search(r"^  version: (\S+)", block, re.M).group(1)
    path = tempfile.mktemp(suffix=".jar")
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr(f"META-INF/maven/{group}/{artifact}/pom.properties", f"groupId={group}\nartifactId={artifact}\nversion={version}\n")
        for name, data in files_under(directory, "").items():
            z.writestr(name.lstrip("/"), data)
    data = open(path, "rb").read()
    os.remove(path)
    return data

def case(name, workload, packages, as_jars, version=None):
    files = files_under(os.path.join(resources, "workloads", workload), "/work/project")
    classpath = []
    for p in packages:
        if as_jars:
            files[f"/work/lib/{p}.jar"] = package_jar(os.path.join(resources, "packages", p), version)
            classpath.append(f"/work/lib/{p}.jar")
        else:
            files.update(files_under(os.path.join(resources, "packages", p), f"/work/lib/{p}"))
            classpath.append(f"/work/lib/{p}")
    args = ["profile", "generate", "--project", "/work/project", "--classpath", ":".join(classpath),
            "--name", workload, "--workload-uri", "https://services.example.com/" + workload]
    with tempfile.TemporaryDirectory() as temp:
        for path, data in files.items():
            target = temp + path
            os.makedirs(os.path.dirname(target), exist_ok=True)
            open(target, "wb").write(data)
        local = [a.replace("/work/", temp + "/work/") for a in args]
        run = subprocess.run([java, "-jar", jar, *local], capture_output=True)
        expected = {"code": run.returncode, "stdout": run.stdout.decode(), "stderr": run.stderr.decode().replace(temp + "/work/", "/work/")}
    return {"name": name, "files": {p: base64.b64encode(d).decode() for p, d in files.items()}, "args": args, "expected": expected}

cases = []
for name, packages in CASES:
    cases.append(case(name, name, packages.split(","), False))
    cases.append(case(name + " (jars)", name, packages.split(","), True))
cases.append(case("jar identity mismatch", "owned", ["owned-kind-interface"], True, version="9.9.9"))
cases.append(case("rejected workload", "dynamic", ["owned-kind-interface"], False))
json.dump({"cases": cases}, open(output, "w"))
for c in cases:
    print(f"{c['name']}: exit {c['expected']['code']}")
