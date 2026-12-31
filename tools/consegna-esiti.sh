#!/bin/bash
# Mette gli esiti di una prova in una cartella del ramo «prove», sempre la stessa: così l'elenco dei rami non cresce. Uso: consegna-esiti.sh cartella nome
set -u; F=$1; N=$2; R="https://x-access-token:$TOKEN@github.com/$GITHUB_REPOSITORY"; rm -rf "$F"/profilo-*
for k in 1 2 3 4 5 6 7 8 9 10; do D=$(mktemp -d); git clone -q --depth 1 -b prove "$R" "$D" && mkdir -p "$D/ultima" && rm -rf "$D/ultima/$N" && cp -r "$F" "$D/ultima/$N" && cd "$D" && git add -A && git -c user.name=github-actions -c user.email=github-actions@github.com commit -qm "Esiti: $N" && git push -q origin prove && exit 0; cd /; rm -rf "$D"; sleep $((RANDOM % 6 + 2)); done; exit 1
