#!/usr/bin/env python3
from outdoor_ci_scope import main
from cross_integration_ci_scope import COMBINED_PREFIXES

if __name__ == '__main__':
    main(prefixes=COMBINED_PREFIXES, workflow='.github/workflows/experience-batch-reception.yml')
