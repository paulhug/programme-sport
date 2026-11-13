#!/bin/bash
# repo|fichier|nom
cd /tmp/aibench
while IFS='|' read -r repo file name; do
  [ -z "$repo" ] && continue
  [ -f "res-$name.json" ] && continue
  [ -f "$file" ] || curl -sL -m 1200 -o "$file" "https://huggingface.co/litert-community/$repo/resolve/main/$file"
  timeout 3000 ./venv/bin/python bench.py "$file" "$name" "res-$name.json" > "log-$name.txt" 2>&1
  rm -f "$file" "$file"_*
done < models.txt
echo ALLDONE
