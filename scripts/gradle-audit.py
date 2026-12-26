"""Check public Maven coordinates from the Gradle runtime dependency report."""
import json
import re
import sys
from urllib.request import Request, urlopen
coords = set(re.findall(r'([\w.\-]+:[\w.\-]+):([\w.\-]+)(?: -> ([\w.\-]+))?',sys.stdin.read()))
if not coords:
    raise SystemExit("No modules found")
queries = [dict(package=dict(ecosystem="Maven",name=name),version=updated or version)
           for name,version,updated in sorted(coords)]
request = Request("https://api.osv.dev/v1/querybatch",json.dumps({"queries":queries}).encode(),
                  {"Content-Type":"application/json"})
with urlopen(request, timeout=60) as response:
    results = json.load(response)["results"]
for query,result in zip(queries,results,strict=True):
    for finding in result.get("vulns",[]):
        print("::warning::",query["package"]["name"],query["version"],finding["id"])
