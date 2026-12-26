#!/bin/sh
# Mette insieme la versione HTML con stili, modelli e font dell'app.
set -e
cd "$(dirname "$0")/.."
rm -rf dist-web && cp -r web dist-web && cp -r app/src/main/assets dist-web/assets
mkdir -p dist-web/assets/motore && mv dist-web/motore/motore.js dist-web/assets/motore/ && rmdir dist-web/motore
cp app/src/main/res/font/*.ttf dist-web/assets/font/
