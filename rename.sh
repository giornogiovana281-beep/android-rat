#!/bin/bash
RANDOM_ID=$(head /dev/urandom | tr -dc a-z | head -c 8)
NEW_APP_ID="com.sys.$RANDOM_ID"

echo "Renaming applicationId to: $NEW_APP_ID"

# Change ONLY the applicationId, keeping the Java namespace intact for JNI
sed -i "s/applicationId \"com.x.rat\"/applicationId \"$NEW_APP_ID\"/" app/build.gradle
