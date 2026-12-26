#!/usr/bin/env bash
# Заглушка google-services.json для автозбірки: справжній файл у git не лежить.
cd "$(dirname "$0")/.." || exit 1
key="AIza$(printf '0%.0s' $(seq 35))"
cat > app/google-services.json <<JSON
{"project_info":{"project_number":"1","project_id":"tepera-ci","storage_bucket":"tepera-ci.appspot.com"},
 "client":[{"client_info":{"mobilesdk_app_id":"1:1:android:0000000000000000","android_client_info":{"package_name":"com.serkodesign.tepera"}},
 "oauth_client":[],"api_key":[{"current_key":"$key"}],"services":{"appinvite_service":{"other_platform_oauth_client":[]}}}],
 "configuration_version":"1"}
JSON
