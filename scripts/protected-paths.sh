# Захищені файли зі списку «Спершу спитай власника» в CLAUDE.md. Підключають guard-release-files.sh (на комп'ютері)
# і check-protected.sh (GitHub і хмара). Зміна тут діє в обох місцях.
MANIFEST='AndroidManifest\.xml|gate_accessibility_service\.xml|GateAccessibilityService\.kt|AccessibilityDisclosureScreen\.kt'
SECRETS='key\.properties|\.jks|\.keystore|\.p12|keystore/|google-services\.json'
GUARDS='\.claude/settings(\.local)?\.json|\.claude/agents/|guard-release-files|session-sync\.sh|protected-paths|check-protected|scripts/release\.sh|\.github/workflows/|(^|/)CLAUDE\.md'
GRADLE='gradle-wrapper\.(properties|jar)|gradle\.properties|gradle-daemon-jvm\.properties|libs\.versions\.toml|settings\.gradle\.kts'
DB='data/local/(AppDatabase|Migrations|Converters)\.kt|data/local/entity/|app/schemas/|backup_rules\.xml|data_extraction_rules\.xml'
# Тексти для Play, SRS, DECISIONS і VERIFICATION згоди не потребують (рішення 02.01.2027): у Play їх вставляє сам власник.
DOCS='docs/(CNAME|index\.(html|md)|app\.html|privacy-policy\.md)'
ANALYTICS='tepera/analytics/|AnalyticsConsentDialog|AnalyticsCleanupWorker|CrashReporting'
STRINGS='values[a-z-]*/strings\.xml'
DISCLOSURE='a11y_(disclosure|service)_'
# Що в *.gradle.kts потребує згоди. Зміна versionCode/versionName проходить без запитання.
BUILD_RISK='signingConfig|storeFile|storePassword|keyAlias|keyPassword|keystoreProperties|applicationId|targetSdk|minSdk|compileSdk|GATE_ACCESSIBILITY|manifest\.srcFile|POSTHOG|([iI]mplementation|[aA]pi|ksp|[cC]ompileOnly|platform|id)\(|version[[:space:]]+"'
