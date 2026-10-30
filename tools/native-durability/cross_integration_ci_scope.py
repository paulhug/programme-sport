#!/usr/bin/env python3
"""Reuse the qualified push-scope guard with the combined production inputs."""
from outdoor_ci_scope import main, PREFIXES

COMBINED_PREFIXES = PREFIXES + ('domain-model/src/main/', 'engine-core/src/main/', 'experience-2027/src/main/')
COMBINED_WORKFLOW = '.github/workflows/cross-integration-reception.yml'

if __name__ == '__main__':
    main(prefixes=COMBINED_PREFIXES, workflow=COMBINED_WORKFLOW)
