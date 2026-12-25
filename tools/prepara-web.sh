#!/bin/sh
# Mette insieme la versione HTML con stili, modelli e font dell'app.
set -e
cd "$(dirname "$0")/.."
rm -rf dist-web && cp -r web dist-web && cp -r app/src/main/assets dist-web/assets
rm -rf dist-web/assets/brouter && cp app/src/main/res/font/*.ttf dist-web/assets/font/
