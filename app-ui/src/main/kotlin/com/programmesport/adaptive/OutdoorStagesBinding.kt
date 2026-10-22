package com.programmesport.adaptive

import com.programmesport.experience.outdoor.*
import com.programmesport.outing.*
import java.time.ZoneId

/** Lecture des seuls points réellement rattachés et durées du roadbook canonique. */
internal fun outdoorStagesInput(sheet:RoadbookSheet.Sheet,book:Roadbook?,zone:ZoneId):StagesInput2027 {
    val declared=book?.points.orEmpty().associateBy { it.id }
    return StagesInput2027(sheet.points.map { p->StagePointInput2027(p.id,StageRole2027.valueOf(p.role.name),p.name,
        p.attach==RoadbookSheet.Attach.ON_TRACE,p.alongM,p.arriveUtcMillis,p.sunlightFr,
        p.id in declared,declared[p.id]?.pauseSeconds) },
        sheet.legs.map { l->StageLegInput2027(l.fromId,l.toId,l.distanceM,
            FigureKind2027.valueOf(l.moving.kind.name),l.moving.value,
            if(l.moving.kind==com.programmesport.OutingFigures.Kind.UNCERTAIN) FigureCause2027.UNKNOWN else FigureCause2027.NONE) },zone)
}
internal fun outdoorStagesScene(view:OutdoorGuidanceView,book:Roadbook?,zone:ZoneId):StagesScene2027? =
    view.sheet?.let { sheet -> OutdoorStages.scene(outdoorStagesInput(sheet,book,zone),
        view.roadbook?.stages.orEmpty().associate { it.id to StageState2027.valueOf(it.state.name) },view.roadbook?.nextId) }
