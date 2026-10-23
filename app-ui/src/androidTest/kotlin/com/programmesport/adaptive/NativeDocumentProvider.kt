package com.programmesport.adaptive

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File

/** A real Binder ContentResolver boundary containing only fixed synthetic TCX data. */
class NativeDocumentProvider:ContentProvider() {
    override fun onCreate()=true
    override fun getType(uri:Uri)="application/octet-stream"
    override fun query(uri:Uri,projection:Array<out String>?,selection:String?,args:Array<out String>?,order:String?):Cursor?=null
    override fun insert(uri:Uri,values:ContentValues?):Uri?=null
    override fun delete(uri:Uri,selection:String?,args:Array<out String>?)=0
    override fun update(uri:Uri,values:ContentValues?,selection:String?,args:Array<out String>?)=0
    override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor {
        require(mode=="r")
        val asset=when(uri.lastPathSegment) {
            "it-courmayeur.pmtiles"->"it-courmayeur.json"
            "nz-aoraki.pmtiles"->"nz-aoraki.json"
            else->null
        }
        if(asset!=null) {
            val text=context!!.assets.open(asset).bufferedReader().use {it.readText()}
            val (card,lines,places)=com.programmesport.regional.RegionalAtlas.parseCompact(text)
            val file=File(context!!.cacheDir,"native-synthetic-region.pmtiles")
            file.writeBytes(com.programmesport.regional.RegionalAtlas.build(card,lines,places))
            return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
        }
        if(uri.lastPathSegment=="failed.tcx") {
            val pipe=ParcelFileDescriptor.createReliablePipe()
            pipe[1].closeWithError("Synthetic provider disconnected")
            return pipe[0]
        }
        val file=File(context!!.cacheDir,"native-synthetic-document.tcx")
        file.writeText(if(uri.lastPathSegment=="empty.tcx") "" else
            """<TrainingCenterDatabase><Activities><Activity Sport="Running"><Id>2026-01-02T10:00:00Z</Id><Lap><TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>2000</DistanceMeters></Lap></Activity></Activities></TrainingCenterDatabase>""")
        return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
    }
}
