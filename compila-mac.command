#!/bin/bash
# Comando unico per Mac (va anche su Linux). Dal Terminale: bash compila-mac.command
cd "$(dirname "$0")" || exit 1
if ! python3 -c 'import sys; sys.exit(sys.version_info < (3, 9))' 2>/dev/null; then
  echo "Manca Python. Su Mac si installa con: xcode-select --install"; echo "Quando ha finito, riavvia questo comando."; exit 1
fi
python3 -X utf8 compila.py "$@"
