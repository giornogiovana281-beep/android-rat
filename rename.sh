#!/bin/bash
RANDOM_ID=$(head /dev/urandom | tr -dc a-z | head -c 8)
NEW_PKG="com.sys.$RANDOM_ID"

echo "Renaming package to: $NEW_PKG"

# Update namespace and applicationId
sed -i "s/namespace 'com.x.rat'/namespace '$NEW_PKG'/" app/build.gradle
sed -i "s/applicationId \"com.x.rat\"/applicationId \"$NEW_PKG\"/" app/build.gradle

# Rename directory structure
mkdir -p app/src/main/java/com/sys/$RANDOM_ID
cp -r app/src/main/java/com/x/rat/* app/src/main/java/com/sys/$RANDOM_ID/
rm -rf app/src/main/java/com/x/rat

# Update package declarations in all Java files
find app/src/main/java/com/sys/$RANDOM_ID -name "*.java" -exec sed -i "s/package com.x.rat;/package $NEW_PKG;/" {} +

# Update AndroidManifest.xml references
sed -i "s/com.x.rat/$NEW_PKG/g" app/src/main/AndroidManifest.xml
