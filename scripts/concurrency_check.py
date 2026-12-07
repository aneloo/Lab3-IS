import json, sys, threading, urllib.request, http.cookiejar, uuid, time, collections
import os
BASE = os.environ.get("BASE_URL", "http://localhost:8080/is-lab3/api")

class Client:
    def __init__(self, user, pwd="pass1", register=False):
        self.jar = http.cookiejar.CookieJar()
        self.op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jar))
        st, body = self.req("POST", "/auth/register" if register else "/auth/login", {"username": user, "password": pwd})
        if st != 200 and register:
            st, body = self.req("POST", "/auth/login", {"username": user, "password": pwd})
        assert st == 200, (st, body)
    def req(self, method, path, body=None, raw=None, headers=None):
        data = raw if raw is not None else (json.dumps(body).encode() if body is not None else None)
        r = urllib.request.Request(BASE + path, data=data, method=method)
        r.add_header("Content-Type", "application/json")
        for k, v in (headers or {}).items(): r.add_header(k, v)
        try:
            with self.op.open(r, timeout=60) as resp:
                t = resp.read().decode(); return resp.status, (json.loads(t) if t else None)
        except urllib.error.HTTPError as e:
            t = e.read().decode(); return e.code, (json.loads(t) if t else None)

def creature(name, x, y, capital=False, gov="HOBBIT", city=None):
    return {"name": name, "age": 10, "creatureType": "HOBBIT", "attackLevel": 5, "defenseLevel": 1.5,
            "coordinates": {"x": x, "y": y},
            "creatureLocation": {"name": city or ("City-" + name), "area": 1, "population": 10, "governor": gov, "capital": capital}}

def parallel(n, fn):
    barrier = threading.Barrier(n); res = [None]*n
    def run(i):
        barrier.wait(); res[i] = fn(i)
    ts = [threading.Thread(target=run, args=(i,)) for i in range(n)]
    [t.start() for t in ts]; [t.join() for t in ts]
    return res

def codes(res): return dict(collections.Counter(r[0] for r in res))
N = int(sys.argv[1]) if len(sys.argv) > 1 else 10
tag = uuid.uuid4().hex[:6]
import random
OFF = random.randint(1, 10**6) * 1000.0
admins = [Client(f"adm{i}_{tag}", register=True) for i in range(N)]
a0 = Client(sys.argv[2] if len(sys.argv) > 2 else "admin", sys.argv[3] if len(sys.argv) > 3 else "admin123", register=True)
ok = True
def check(title, cond, info):
    global ok; ok &= cond; print(("PASS " if cond else "FAIL ") + title, info)

name = "Dup-" + tag
res = parallel(N, lambda i: admins[i].req("POST", "/creatures", creature(name, OFF + 1000 + i, i)))
st, page = a0.req("GET", "/creatures?name=" + name)
check("U1 одинаковое имя", codes(res).get(201) == 1 and page["total"] == 1, (codes(res), "в БД:", page["total"]))
res = parallel(N, lambda i: admins[i].req("POST", "/creatures", creature(f"C{i}-{tag}", OFF + 777.5, float(hash(tag) % 1000))))
check("U2 одинаковые координаты", codes(res).get(201) == 1, codes(res))
gov = "GOLLUM"
res = parallel(N, lambda i: admins[i].req("POST", "/creatures", creature(f"Cap{i}-{tag}", OFF + 5000 + i, 1, capital=True, gov=gov)))
check("U3 столица (может быть 0 если уже есть)", codes(res).get(201, 0) <= 1, codes(res))
res = parallel(N, lambda i: admins[i].req("POST", "/creatures", creature(f"Uniq{i}-{tag}", OFF + 9000 + i, i)))
check("разные объекты создаются все", codes(res).get(201) == N, codes(res))
ids = [r[1]["id"] for r in res if r[0] == 201]
target = ids[0]; st, obj = a0.req("GET", f"/creatures/{target}"); v = obj["version"]
res = parallel(N, lambda i: admins[i].req("PUT", f"/creatures/{target}?version={v}", {**creature(f"Upd{i}-{tag}", OFF + 9000, 0), "age": 20 + i}))
st, obj2 = a0.req("GET", f"/creatures/{target}")
check("одновременное изменение", codes(res).get(200) == 1 and obj2["version"] == v + 1, (codes(res), "версия", v, "->", obj2["version"]))
target = ids[1]
res = parallel(N, lambda i: admins[i].req("DELETE", f"/creatures/{target}"))
check("одновременное удаление", codes(res).get(204) == 1 and codes(res).get(404) == N - 1, codes(res))
target = ids[2]; st, obj = a0.req("GET", f"/creatures/{target}"); v = obj["version"]
res = parallel(N, lambda i: admins[i].req("DELETE", f"/creatures/{target}") if i % 2 == 0 else admins[i].req("PUT", f"/creatures/{target}?version={v}", creature(f"UD{i}-{tag}", OFF + 9002, 2)))
st, _ = a0.req("GET", f"/creatures/{target}")
check("изменение vs удаление", st == 404 and 500 not in codes(res) and 503 not in codes(res), codes(res))
def imp(i):
    recs = [creature(f"Imp{j}-{tag}", OFF + 20000 + i * 100 + j, j) for j in range(5)]  # одинаковые имена во всех файлах
    return admins[i].req("POST", "/imports", raw=json.dumps(recs).encode(), headers={"X-File-Name": f"f{i}.json"})
res = parallel(N, imp)
st, page = a0.req("GET", "/creatures?name=Imp0-" + tag)
check("импорт: только один файл из пересекающихся", codes(res).get(201) == 1 and page["total"] == 1, codes(res))
recs = [creature(f"Atom{j}-{tag}", OFF + 30000 + j, j) for j in range(10)]; recs[-1]["age"] = -1
st, r = a0.req("POST", "/imports", raw=json.dumps(recs).encode())
st2, page = a0.req("GET", "/creatures?name=Atom0-" + tag)
check("импорт атомарен", st == 422 and page["total"] == 0, (st, r["errors"][:2], "создано:", page["total"]))
def imp2(i):
    recs = [creature(f"Par{i}-{j}-{tag}", OFF + 40000 + i * 100 + j, j) for j in range(20)]
    return admins[i].req("POST", "/imports", raw=json.dumps(recs).encode())
res = parallel(N, imp2)
check("независимые импорты все успешны", codes(res).get(201) == N, codes(res))
print("ИТОГ:", "OK" if ok else "ЕСТЬ ОШИБКИ")
