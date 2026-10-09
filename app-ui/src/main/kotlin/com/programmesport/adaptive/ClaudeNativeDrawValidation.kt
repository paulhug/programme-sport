// ADOPTÉ PAR CLAUDE (2026-10-09) : préparation Work `57467b9`, relue et intégrée au produit.

package com.programmesport.adaptive

import com.programmesport.anatomy.*
import com.programmesport.visual.guide.GuideScene

/** Validation once before Android Path/Paint compilation, not per replay frame. */
internal fun requireNativeScene(layers: List<List<DrawOp>>,offsets: List<Pair<Float,Float>>,box: Bounds) {
    require(layers.size==offsets.size) {"NATIVE_LAYER_OFFSET_COUNT"}
    require(listOf(box.left,box.top,box.right,box.bottom,box.width,box.height).all {it.isFinite()} && box.width>0f && box.height>0f)
    require(offsets.all {it.first.isFinite() && it.second.isFinite()})
    fun path(path: VectorPath) {path.commands.forEach {cmd->
        val values=when(cmd) {
            is PathCommand.MoveTo->listOf(cmd.x,cmd.y);is PathCommand.LineTo->listOf(cmd.x,cmd.y)
            is PathCommand.CubicTo->listOf(cmd.x1,cmd.y1,cmd.x2,cmd.y2,cmd.x,cmd.y);PathCommand.Close->emptyList()
        };require(values.all {it.isFinite()})
    } }
    fun fill(fill: Fill) {
        val stops=when(fill) {
            is Fill.Solid->return
            is Fill.Radial->{require(listOf(fill.cx,fill.cy,fill.radius).all {it.isFinite()} && fill.radius>0f);fill.stops}
            is Fill.Linear->{require(listOf(fill.x0,fill.y0,fill.x1,fill.y1).all {it.isFinite()})
                require(fill.stopAlphas.all {it.isFinite() && it in 0f..1f});fill.stops}
        }
        require(stops.size>=2 && stops.all {it.first.isFinite() && it.first in 0f..1f} && stops.zipWithNext().all {it.first.first<=it.second.first})
    }
    layers.flatten().forEach {op->when(op) {
        is DrawOp.FillPath->{path(op.path);op.clip?.let(::path);fill(op.fill);require(op.alpha.isFinite() && op.alpha in 0f..1f)}
        is DrawOp.StrokePath->{path(op.path);op.clip?.let(::path);require(op.width.isFinite() && op.width>=0f && op.alpha.isFinite() && op.alpha in 0f..1f)
            op.dash?.let {require(it.size>=2 && it.size%2==0 && it.all {d->d.isFinite() && d>0f})}}
        is DrawOp.Glow->{path(op.path);require(op.radius.isFinite() && op.radius>0f && op.alpha.isFinite() && op.alpha in 0f..1f)}
        is DrawOp.GroundShadow->{require(listOf(op.cx,op.cy,op.rx,op.ry,op.cx-op.rx,op.cx+op.rx,op.cy-op.ry,op.cy+op.ry).all {it.isFinite()})
            require(op.rx>=0f && op.ry>0f && op.alpha.isFinite() && op.alpha in 0f..1f)}
    } }
}

/** Labels and touch zones are also part of the Android boundary, not just DrawOps. */
internal fun requireNativeGuide(scene: GuideScene) {
    requireNativeScene(listOf(scene.scene.ops),listOf(0f to 0f),scene.scene.viewBox)
    require(scene.scene.labels.all {it.at.x.isFinite() && it.at.y.isFinite()})
    require(scene.touch.all {zone->zone.center.x.isFinite() && zone.center.y.isFinite() && zone.radius.isFinite() && zone.radius>=0f &&
        zone.polygon.all {it.x.isFinite() && it.y.isFinite()}})
}
