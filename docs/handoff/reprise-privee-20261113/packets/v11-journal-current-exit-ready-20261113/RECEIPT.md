# Current draft exit addendum

Two function conversions only in Forms.kt: GoalFormEditor and EquipmentFormEditor now evaluate dirty state when Close is invoked. A field event delivered to a previously rendered close action before the next frame cannot bypass explicit discard confirmation. No Main/VM/Repository changes, no completion helper dependency; source here is stable four-form + current-draft save fix + this exit fix.

Two SDK34/36 Compose tests WRITTEN NOT EXECUTED invoke real field SetText then captured Close OnClick within one runOnIdle, verify no dismissal, discard confirmation, cancel and retained entered value. No local Gradle/Android/Git/CI execution. This additional snapshot is separate from the imminent publication and does not require delaying it.
