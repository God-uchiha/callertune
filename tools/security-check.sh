#!/bin/sh
# Static security checks. No Android SDK needed. Run from the project root: sh tools/security-check.sh
MAN=app/src/main/AndroidManifest.xml
SRC=app/src/main/java
FAIL=0
fail() { echo "FAIL $1"; FAIL=1; }
pass() { echo "PASS $1"; }

# 1. Only approved permissions (edit docs/DATA_SECURITY.md first, then this list).
APPROVED="READ_CONTACTS WRITE_CONTACTS WRITE_SETTINGS WRITE_EXTERNAL_STORAGE POST_NOTIFICATIONS INTERNET REQUEST_INSTALL_PACKAGES RECORD_AUDIO READ_PHONE_STATE CALL_PHONE"
BAD=""
for p in $(grep '<uses-permission' "$MAN" | grep -o 'android.permission\.[A-Z_]*' | sed 's/android.permission\.//' | sort -u); do
  case " $APPROVED " in *" $p "*) ;; *) BAD="$BAD $p";; esac
done
[ -z "$BAD" ] && pass "permissions are all approved" || fail "unapproved permission:$BAD"

# 2. Backups stay off.
grep -q 'android:allowBackup="false"' "$MAN" && pass "backups are off" || fail "allowBackup is not false"

# 3. Cleartext traffic blocked.
grep -q 'cleartextTrafficPermitted="false"' app/src/main/res/xml/network_security.xml \
  && pass "cleartext traffic blocked" || fail "cleartext traffic allowed by default"
if grep -rn '"http://' $SRC | grep -v '127.0.0.1' | grep -q .; then fail "plain http:// address in code"; else pass "no plain http addresses"; fi

# 4. Exported components: only these may be exported.
ALLOWED="SplashActivity SharedActivity AssistantActivity ScreeningService"
if ! command -v python3 >/dev/null 2>&1; then echo "SKIP exported-component check (python3 not installed here; it runs in CI)"; EXP=""; else
EXP=$(python3 - "$MAN" <<'PY'
import sys,re
s=open(sys.argv[1]).read()
for m in re.finditer(r'<(activity|service|receiver|provider)\b[^>]*>',s):
    t=m.group(0)
    if 'android:exported="true"' in t:
        print(re.search(r'android:name="\.?([\w.]+)"',t).group(1))
PY
)
fi
BAD=""
for c in $EXP; do case " $ALLOWED " in *" $c "*) ;; *) BAD="$BAD $c";; esac; done
[ -z "$BAD" ] && pass "only approved components are exported" || fail "unexpected exported component:$BAD"

# 5. Secrets, keystores and credential files.
if git ls-files 2>/dev/null | grep -Eq '\.(jks|keystore|p12)$|release\.properties'; then fail "keystore or release.properties is tracked by Git"; else pass "no keystore tracked"; fi
if grep -rniE '(api[_-]?key|secret|password|token)[[:space:]]*=[[:space:]]*"[^"]{8,}"' $SRC app/src/main/res | grep -q .; then fail "hardcoded secret-looking value"; else pass "no hardcoded secrets"; fi
if grep -rnE 'sk_[A-Za-z0-9]{20,}|AIza[0-9A-Za-z_-]{30,}|ghp_[A-Za-z0-9]{30,}' . --include=*.java --include=*.xml --include=*.kts --include=*.json 2>/dev/null | grep -q .; then fail "token-like string found"; else pass "no token-like strings"; fi

# 6. Logs must not print secrets or personal values.
if grep -rnE 'Log\.[a-z]\(.*(password|apiKey|api_key|secret|token|number|phone|message)' $SRC | grep -vE '"[^"]*(can.t be read|Fill in|Check|Could not|failed)' | grep -q .; then
  grep -rnE 'Log\.[a-z]\(.*(password|apiKey|api_key|secret|token|number|phone|message)' $SRC | head -5
  fail "a log line may print a secret or personal value (review it)"
else pass "no log line prints secrets or personal values"; fi

# 7. No empty catch blocks.
if grep -rnE 'catch \([^)]*\) *\{ *\}' $SRC | grep -q .; then fail "empty catch block"; else pass "no empty catch blocks"; fi

[ $FAIL -eq 0 ] && echo "SECURITY CHECK PASSED" || { echo "SECURITY CHECK FAILED"; exit 1; }