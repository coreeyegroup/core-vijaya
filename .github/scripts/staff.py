"""Signs in like a person, through the public address: password, new password, authenticator code.

usage: staff.py <state file> <base url> <login id> [--first <one-time password>] [--test] me | patient <given name> | find <name>
--test: with test patients, as the switch on the screen does.
Prints one line with the result. Used only by the installation test, with throwaway accounts.
"""
import base64, hashlib, hmac, html.parser, http.cookiejar, json, os, struct, sys, time, urllib.parse, urllib.request, urllib.error


class Forms(html.parser.HTMLParser):
    def __init__(self):
        super().__init__()
        self.forms, self.text = [], []

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        if tag == "form":
            self.forms.append({"action": a.get("action"), "fields": {}})
        elif tag == "input" and self.forms and a.get("name"):
            self.forms[-1]["fields"][a["name"]] = a.get("value") or ""

    def handle_data(self, data):
        if data.strip():
            self.text.append(data.strip())


def code(secret):
    digest = hmac.new(secret.encode(), struct.pack(">Q", int(time.time()) // 30), hashlib.sha1).digest()
    o = digest[-1] & 15
    return "%06d" % ((struct.unpack(">I", digest[o:o + 4])[0] & 0x7FFFFFFF) % 1_000_000)


args = sys.argv[1:]
state_file, base, login = args[:3]
args = args[3:]
state = json.load(open(state_file)) if os.path.exists(state_file) else {}
me = state.setdefault(login, {})
if args[0] == "--first":
    me.clear()
    me["password"] = args[1]
    args = args[2:]

extra = {}
if args[0] == "--test":
    extra, args = {"X-Test-Patients": "on"}, args[1:]

jar = http.cookiejar.CookieJar()
web = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))


def call(url, data=None, headers=None):
    try:
        r = web.open(urllib.request.Request(url, data, headers or {}), timeout=30)
    except urllib.error.HTTPError as e:
        r = e
    return r.status, r.geturl(), r.read().decode(errors="replace")


status, url, page = call(base + "/api/oauth2/authorization/keycloak")
tried = False
for _ in range(6):
    if "/auth/" not in url:
        break
    f = Forms()
    f.feed(page)
    form = next((x for x in f.forms if x["action"]), None)
    if form is None:
        sys.exit("no form on the sign-in page (%s): %s" % (status, " ".join(f.text)[:300]))
    fields = form["fields"]
    if "password-new" in fields:
        me["password"] = "Changed-" + base64.b32encode(os.urandom(10)).decode() + "a1"
        fields["password-new"] = fields["password-confirm"] = me["password"]
    elif "totpSecret" in fields:
        me["secret"] = fields["totpSecret"]
        fields["totp"] = me["last"] = code(me["secret"])
        fields["userLabel"] = "test"
    elif "otp" in fields:
        while code(me["secret"]) == me.get("last"):  # a code works only once
            time.sleep(1)
        fields["otp"] = me["last"] = code(me["secret"])
    else:
        if tried:  # refused; once more would only lock the login
            break
        tried = True
        fields.update(username=login, password=me["password"])
    before = url
    status, url, page = call(urllib.parse.urljoin(url, form["action"]), urllib.parse.urlencode(fields).encode())
json.dump(state, open(state_file, "w"))
status, _, body = call(base + "/api/v1/me", headers=extra)
if status != 200:
    f = Forms()
    f.feed(page)
    sys.exit("sign-in failed (%s) at %s: %s" % (status, url.split("?")[0], " ".join(f.text)[:300]))
who = json.loads(body)
if args[0] == "me":
    print("signed in: %s demo=%s centres=%d test=%s" % (who["displayName"], str(who["demoTenant"]).lower(), len(who["centres"]), str(who.get("testPatients")).lower()))
elif args[0] == "find":
    status, _, body = call(base + "/api/v1/patients?q=" + urllib.parse.quote(args[1]), headers=extra)
    if status != 200:
        sys.exit("search failed: %s %s" % (status, body[:300]))
    print("found: %s" % (" ".join(p["uhid"] for p in json.loads(body)) or "nobody"))
else:
    token = next(c.value for c in jar if c.name == "XSRF-TOKEN")
    status, _, body = call(base + "/api/v1/patients", json.dumps({
        "centreId": who["centres"][0]["centreId"], "givenName": args[1], "familyName": "Test", "sex": "FEMALE", "ageYears": 40,
        "mobile": "9000000000", "confirmNotDuplicate": True}).encode(), {**extra, "Content-Type": "application/json", "X-XSRF-TOKEN": urllib.parse.unquote(token)})
    print("patient registered: %s" % json.loads(body).get("uhid") if status in (200, 201) else sys.exit("registration failed: %s %s" % (status, body[:300])))
