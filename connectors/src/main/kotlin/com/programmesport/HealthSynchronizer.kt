package com.programmesport

/** Each cursor moves only when the same atomic checkpoint contains all pending changes. */
class HealthSynchronizer(private val gateway: HealthGateway, private val store: HealthSyncStore) {
    private val aggregates = setOf(HealthCategory.STEPS, HealthCategory.SLEEP)

    suspend fun pending(granted: Set<HealthCategory>): HealthSyncCheckpoint {
        val checkpoint = store.load()
        val old = checkpoint.state
        val next =
            old.copy(
                cursors = old.cursors.filterKeys { it in granted },
                records = old.records.filter { it.category in granted },
                deletions = old.deletions.filter { it.category in granted },
                selected = old.selected.intersect(granted),
            )
        return if (next == old) checkpoint else store.save(checkpoint.revision, next)
    }

    suspend fun collect(
        categories: Set<HealthCategory>,
        window: HealthWindow,
        journal: HealthJournalSnapshot,
        ensureAccess: suspend () -> Unit = {},
    ): Pair<HealthSyncCheckpoint, Int> {
        require(
            categories.isNotEmpty() &&
                window.until > window.from &&
                window.until - window.from <= 29L * 86400000
        )
        ensureAccess()
        var checkpoint = store.load()
        var omitted = 0
        val known =
            (journal.knownSourceIds +
                    journal.historicalLinks.keys +
                    journal.heads
                        .filter {
                            it.source in setOf(HealthImport.SOURCE, HealthSourcePriority.SEPARATE)
                        }
                        .mapNotNull { it.sourceId } +
                    checkpoint.state.records.map { it.sourceId } +
                    checkpoint.state.deletions.map { it.sourceId })
                .toMutableSet()
        suspend fun save(state: HealthSyncState) {
            ensureAccess()
            require(state.records.size + state.deletions.size <= 5000) {
                "Trop de changements en attente. Vérifiez l’aperçu enregistré avant de poursuivre."
            }
            checkpoint = store.save(checkpoint.revision, state)
        }
        fun merge(
            changes: List<HealthChange>,
            state: HealthSyncState = checkpoint.state,
        ): HealthSyncState {
            val records = state.records.associateBy { it.sourceId }.toMutableMap()
            val deletions = state.deletions.associateBy { it.sourceId }.toMutableMap()
            changes.forEach { change ->
                when (change) {
                    is HealthChange.Upsert -> {
                        val r = change.record
                        require(r.category in categories && HealthImport.validate(r))
                        require(r.at >= window.from || r.sourceId in known)
                        known += r.sourceId
                        records[r.sourceId] = r
                        deletions.remove(r.sourceId)
                    }
                    is HealthChange.Delete -> {
                        val d = change.deletion
                        require(
                            d.category in categories &&
                                d.category !in aggregates &&
                                d.sourceId.startsWith("record/") &&
                                d.sourceId.length > 7
                        )
                        if (d.sourceId in known) {
                            records.remove(d.sourceId)
                            // Keep the first detection instant if the same page is replayed.
                            deletions.putIfAbsent(d.sourceId, d)
                        }
                    }
                }
            }
            return state.copy(
                records = records.values.toList(),
                deletions = deletions.values.toList(),
            )
        }
        suspend fun fullRead(category: HealthCategory, cursor: HealthCursor?) {
            // Reserve a token BEFORE the snapshot read, preserving changes made during it.
            ensureAccess()
            val token = cursor?.token ?: gateway.changesToken(category)
            ensureAccess()
            val result = gateway.read(setOf(category), window)
            require(
                result.records.all {
                    it.category == category && it.at >= window.from && it.at < window.until
                }
            )
            omitted += result.omitted
            val state = merge(result.records.map { HealthChange.Upsert(it) })
            save(
                state.copy(
                    cursors =
                        state.cursors +
                            (category to
                                HealthCursor(
                                    token,
                                    minOf(cursor?.from ?: window.from, window.from),
                                    window.zone,
                                ))
                )
            )
        }
        suspend fun drain(category: HealthCategory): Boolean {
            val visited = mutableSetOf<String>()
            repeat(100) {
                val cursor = requireNotNull(checkpoint.state.cursors[category])
                require(visited.add(cursor.token)) {
                    "Lecture Health Connect incomplète ; relancez l’aperçu."
                }
                ensureAccess()
                val page = gateway.changes(category, cursor.token, window, known)
                if (page.expired) return false
                require(
                    page.nextToken.isNotBlank() && (!page.hasMore || page.nextToken !in visited)
                )
                require(
                    page.changes.all {
                        when (it) {
                            is HealthChange.Upsert -> it.record.category == category
                            is HealthChange.Delete -> it.deletion.category == category
                        }
                    }
                )
                val state = merge(page.changes)
                save(
                    state.copy(
                        cursors = state.cursors + (category to cursor.copy(token = page.nextToken))
                    )
                )
                omitted += page.omitted
                if (!page.hasMore) return true
            }
            error("Trop de pages. Les changements déjà lus sont conservés ; relancez l’aperçu.")
        }
        save(checkpoint.state.copy(selected = categories, window = window))
        for (category in (categories - aggregates).sortedBy { it.name }) {
            val old = checkpoint.state.cursors[category]
            if (old == null) fullRead(category, null)
            if (!drain(category)) {
                save(
                    checkpoint.state.copy(
                        notice =
                            "Le suivi de ${category.title.lowercase()} a expiré : relecture de la période choisie. Les suppressions survenues pendant cette interruption ne peuvent pas être reconstituées ; les données locales sont conservées."
                    )
                )
                fullRead(category, null)
                require(drain(category)) { "Suivi Health Connect expiré ; réessayez." }
            } else if (old != null && (window.from < old.from || window.zone != old.zone)) {
                fullRead(category, checkpoint.state.cursors[category])
                require(drain(category))
            }
        }
        val totals = categories.intersect(aggregates)
        if (totals.isNotEmpty()) {
            ensureAccess()
            val result = gateway.read(totals, window)
            require(
                result.records.all {
                    it.category in totals && it.at >= window.from && it.at < window.until
                }
            )
            save(merge(result.records.map { HealthChange.Upsert(it) }))
            omitted += result.omitted
        }
        save(checkpoint.state.copy(checkedAt = window.until))
        return checkpoint to omitted
    }

    fun review(
        checkpoint: HealthSyncCheckpoint,
        journal: HealthJournalSnapshot,
    ): HealthImportReview {
        val state = checkpoint.state
        return HealthImport.review(
                state.records.filter { it.category in state.selected },
                journal,
                state.deletions.filter { it.category in state.selected },
            )
            .copy(checkpointRevision = checkpoint.revision)
    }

    suspend fun acknowledge(review: HealthImportReview) {
        val checkpoint = store.load()
        require(checkpoint.revision == review.checkpointRevision) {
            "Le suivi Health Connect a changé. Relancez l’aperçu."
        }
        val ids =
            (review.records.map { it.sourceId } + review.deletions.map { it.sourceId }).toSet()
        store.save(
            checkpoint.revision,
            checkpoint.state.copy(
                records = checkpoint.state.records.filterNot { it.sourceId in ids },
                deletions = checkpoint.state.deletions.filterNot { it.sourceId in ids },
                notice = null,
            ),
        )
    }

    suspend fun clear() = store.clear()
}
