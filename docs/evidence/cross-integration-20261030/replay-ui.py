#!/usr/bin/env python3
"""Rejoue les classes app-ui exactes du reçu, sans sélection implicite supplémentaire."""
import json
import os
from pathlib import Path
import subprocess
classes=json.loads((Path(__file__).parent/'host/app-ui-classes.json').read_text())
args=[os.environ.get('CROSS_GRADLE','./gradlew'),':app-ui:testDebugUnitTest','--max-workers=2','--dependency-verification=strict','--no-daemon','--console=plain']
for name in classes:args+=['--tests',name]
raise SystemExit(subprocess.run(args).returncode)
