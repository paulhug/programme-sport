package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.GeoPoint
import com.programmesport.PlaceResult
import com.programmesport.experience.outdoor.OutdoorCameraPose
import kotlin.math.abs

/** VM-owned RAM only. A place survives its closed card; a destination survives a replaced map host. */
internal class RoutePlannerMapState {
    val place=mutableStateOf<PlaceResult?>(null)
    val noticeVisible=mutableStateOf(false)
    val measuredFraming=OutdoorMeasuredFraming()
    var pendingCenter by mutableStateOf<Destination?>(null)
        private set
    var privateViewport by mutableStateOf(false)
        private set
    fun markPrivate() {privateViewport=true}
    private var deliveredOwner:Any?=null
    private var lastPose:OutdoorCameraPose?=null
    /** Le parcours affiché quand [lastPose] a été retenue (passe 6 du S21+). */
    private var lastPoseRouteId:String?=null
    private var requestedTilt:Double?=null
    private var routeSeen=false
    private var routeId:String?=null
    class Destination(val point:GeoPoint,val zoom:Double)

    fun requestCenter(point:GeoPoint,zoom:Double) {
        if(!point.valid() || !zoom.isFinite() || zoom !in 3.0..18.0)return
        measuredFraming.supersede()
        pendingCenter=Destination(point,zoom);deliveredOwner=null
    }
    fun deliver(controls:OutdoorMapControls) {
        val request=pendingCenter ?: return
        val owner=controls.centerOwner ?: return
        if(deliveredOwner===owner)return
        if(controls.centerWhenReady(owner,request.point,request.zoom))deliveredOwner=owner
    }
    /**
     * Une vue retenue pendant qu'un AUTRE parcours (ou aucun) était affiché ne prime pas sur le cadrage d'une boucle
     * nouvellement sélectionnée (boucle de l'Assistant après une recherche ailleurs). Une rotation sur le même parcours,
     * elle, retrouve sa vue exacte.
     */
    fun restoredCamera(stored:OutdoorCameraPose?,selectedRouteId:String?=null):OutdoorCameraPose? {
        if(lastPose!=null && selectedRouteId!=null && lastPoseRouteId!=selectedRouteId)return null
        val retained=lastPose ?: stored ?: return null
        return requestedTilt?.let {retained.copy(tilt=it)} ?: retained
    }
    fun requestPerspective(tilt:Double) {requestedTilt=NativeMapPerspective.admittedTilt(tilt)}
    fun settled(pose:OutdoorCameraPose,owner:Any?,privateView:Boolean=false):Boolean {
        if(owner==null || !pose.valid())return false
        val angle=requestedTilt
        if(angle!=null && abs(pose.tilt-angle)>1e-4)return false
        val request=pendingCenter
        if(request!=null && (deliveredOwner!==owner || abs(pose.center.lat-request.point.lat)>=1e-7 ||
            abs(pose.center.lon-request.point.lon)>=1e-7 || abs(pose.zoom-request.zoom)>=1e-4))return false
        lastPose=pose;lastPoseRouteId=routeId;requestedTilt=null
        if(privateView)markPrivate()
        if(request!=null && abs(pose.center.lat-request.point.lat)<1e-7 &&
            abs(pose.center.lon-request.point.lon)<1e-7 && abs(pose.zoom-request.zoom)<1e-4)cancelCenter()
        return true
    }
    fun reopen(expected:PlaceResult) {if(place.value==expected)noticeVisible.value=true}
    fun dismiss(expected:PlaceResult) {if(place.value==expected)noticeVisible.value=false}
    fun admits(expected:PlaceResult)=noticeVisible.value && place.value==expected
    fun interact() {noticeVisible.value=false;requestedTilt=null;cancelCenter()}
    fun cancelCenter() {pendingCenter=null;deliveredOwner=null}
    fun clear() {place.value=null;noticeVisible.value=false;cancelCenter()}
    /** Composition recreation is not a new route selection. */
    fun observeRoute(id:String?):Boolean {
        if(routeSeen && routeId==id)return false
        routeSeen=true;routeId=id
        if(id==null)return false
        clear();return true
    }
}
