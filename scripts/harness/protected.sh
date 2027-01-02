# Загальний перелік захищеного. Підключають guard.sh і check-protected.sh; файли проєкту додає .claude/protected.sh.
TAB='	'
SECRETS='key\.properties|\.jks|\.keystore|\.p12|\.p8|\.pem|keystore/|(^|/)\.env(\.(local|production))?$|service-account.*\.json|google-services\.json|GoogleService-Info\.plist'
PROTECTED="\\.claude/(settings(\\.local)?\\.json|agents/|rules/|protected\\.sh|harness\\.lock)|scripts/harness/|\\.github/workflows/|(^|/)CLAUDE\\.md${TAB}Правила або запобіжники Claude Code."
LINES=''
# Теки, які не можна змінювати цілком (rm -rf docs, sed -i docs/*.md).
DIRS='(^|/)(docs|app|src|scripts|design|notes|\.claude|\.github)(/|/?[^/]*\*[^/]*)?$|^(\*|\.|\./)$'
protect() { PROTECTED="$PROTECTED
$1$TAB$2"; }                       # protect 'вираз шляху' 'що це і чим ризикує'
protect_lines() { LINES="$LINES
$1$TAB$2$TAB$3"; }                 # protect_lines 'вираз шляху' 'вираз рядка' 'що це': питає лише про такі рядки; шлях без $ у кінці
protect_dirs() { DIRS="$DIRS|$1"; }
_conf=${HARNESS_PROTECTED:-$(dirname "${BASH_SOURCE[0]}")/../../.claude/protected.sh}
[ -f "$_conf" ] && . "$_conf"
