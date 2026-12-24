package id.ac.ecg.mobileedge.test

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.RecyclerView
import androidx.core.view.descendants
import android.widget.TextView
import android.widget.Button
import android.view.View
import id.ac.ecg.mobileedge.R
import id.ac.ecg.mobileedge.MainActivity
import id.ac.ecg.mobileedge.data.*
import id.ac.ecg.mobileedge.ui.*
import org.junit.Test
import org.json.JSONObject
import java.io.File

class LagunaTest {
    private val inst=InstrumentationRegistry.getInstrumentation()
    private val ctx=inst.targetContext
    private val repo=EvaluationRepository(ctx)
    private val dev=UiDevice.getInstance(inst)
    private val out=File(ctx.getExternalFilesDir(null),"laguna").apply{mkdirs()}
    private val rows by lazy{repo.runSummaries()}
    private fun waitFor(max:Long=12000,ok:()->Boolean){
        val start=android.os.SystemClock.elapsedRealtime()
        while(!ok()){
            check(android.os.SystemClock.elapsedRealtime()-start<max){"Timed out waiting for screen"}
            Thread.sleep(100)
        }
    }
    private fun snap(name:String){
        Thread.sleep(400)
        check(dev.currentPackageName==ctx.packageName)
        check(dev.takeScreenshot(File(out,"$name.png")))
        dev.dumpWindowHierarchy(File(out,"$name.xml"))
    }
    private fun batch(model:String,seed:Int=11,target:String="ptbxl")=rows.first{
        it.mode=="BATCH" && it.modelId.contains(model) && it.modelId.endsWith("202612$seed") && it.datasetId.endsWith(target)
    }
    private val families=listOf("mobile","gru","resnet","lstm")
    private fun group(ids:List<String>)=if(ids.size==4)ids.chunked(2).flatMap{repo.comparisonRuns(it)} else repo.comparisonRuns(ids)
    @Test fun policy(){
        for(target in listOf("ptbxl","sph","cpsc2018")){
            for(seed in 11..15){
                val all=families.map{batch(it,seed,target).id}
                for(n in 2..4){val expected=if(n>=3 && target!="ptbxl")"Versi protokol pengukuran berbeda." else null;val msg=ComparisonDialog.rejection(group(all.take(n)));check(msg==expected){"$target / $seed / $n / $msg"}}
            }
            for(model in families)check(ComparisonDialog.rejection(group((11..14).map{batch(model,it,target).id}))==null)
        }
        val polar=families.map{model->rows.first{it.mode=="STREAM" && it.modelId.contains(model)}.id}
        check(ComparisonDialog.rejection(group(polar))==null)
        val a=batch("mobile").id
        val b=batch("gru").id
        fun reject(reason:String,vararg ids:String) {
            val response=ComparisonDialog.rejection(group(ids.toList()))
            check(response?.contains(reason)==true){response?:"unexpected acceptance"}
        }
        reject("Seed",a,b,batch("resnet",12).id,batch("lstm",12).id)
        reject("Seed",a,batch("gru",13).id)
        reject("Hash dataset",a,b,batch("resnet",11,"sph").id,batch("lstm",11,"sph").id)
        reject("Batch dan Stream",a,b,polar[0],polar[1])
        val invalid=group(listOf(a,b))
        invalid[1].json.getJSONObject("config").put("threads",1)
        check(ComparisonDialog.rejection(invalid)=="Konfigurasi thread/backend berbeda.")
        val altered=group(polar)
        altered.last().json.getJSONObject("stream").put("condition","Different")
        check(ComparisonDialog.rejection(altered)?.contains("Profil")==true)
        check(ComparisonDialog.winners(listOf(1.0,2.0,2.0,1.0),true)==setOf(1,2))
        check(ComparisonDialog.winners(listOf(1.0,2.0),false)==setOf(0))
        check(ComparisonDialog.winners(listOf(Double.NaN,2.0),false).isEmpty())
    }
    @Test fun comparisonPolicyWithStoredRuns(){
        val sameModel=(11..14).map{batch("resnet",it).id}
        val sameSeed=families.map{batch(it).id}
        for(size in 2..4){
            check(ComparisonDialog.rejection(group(sameModel.take(size)))==null)
            check(ComparisonDialog.rejection(group(sameSeed.take(size)))==null)
        }
        val pair=group(sameModel.take(2))
        pair.last().json.put("model_id",pair.first().json.getString("model_id"))
        check(ComparisonDialog.rejection(pair)?.contains("seed berbeda")==true)
        val repeated=group(sameSeed.take(3))
        repeated.last().json.put("model_id",repeated.first().json.getString("model_id"))
        check(ComparisonDialog.rejection(repeated)?.contains("satu hasil")==true)
        check(ComparisonDialog.rejection(group(listOf(batch("gru",12).id,batch("resnet").id)))?.contains("Seed harus")==true)
        val stream=rows.first{it.mode=="STREAM"}
        check(ComparisonDialog.rejection(group(listOf(batch("resnet").id,stream.id)))?.contains("Batch dan Stream")==true)
    }
    @Test fun responsiveTables(){
        val models=group(families.map{batch(it).id})
        ActivityScenario.launch(MainActivity::class.java).use{sc->
            sc.onActivity{a->
                val density=a.resources.displayMetrics.density
                for(size in 2..4){
                    val body=ComparisonDialog.table(a,models.take(size)) as android.view.ViewGroup
                    for(dp in listOf(352,288,388,600,328)){
                        val width=(dp*density).toInt()
                        body.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED))
                        body.layout(0,0,width,body.measuredHeight)
                        val viewport=body.descendants.filterIsInstance<android.widget.HorizontalScrollView>().single()
                        val grid=viewport.getChildAt(0) as android.view.ViewGroup
                        check(grid.width>=viewport.width)
                        if(dp>=328 && size<=3)check(grid.width==viewport.width)
                        val values=grid.descendants.filterIsInstance<TextView>().filter{it.contentDescription!=null}.toList()
                        check(values.size==11*size)
                        for(row in values.chunked(size)){
                            val positions=row.map{v->
                                check(v.lineCount==1 && v.layout.getEllipsisCount(0)==0)
                                val rect=android.graphics.Rect(0,0,v.width,v.height)
                                grid.offsetDescendantRectToMyCoords(v,rect)
                                rect
                            }
                            check(positions.zipWithNext().all{(a,b)->a.right<=b.left})
                        }
                    }
                }
            }
        }
    }
    @Test fun comparisonScreens(){
        val sc=ActivityScenario.launch(MainActivity::class.java)
        sc.use{
            lateinit var list:RecyclerView
            fun button(activity:MainActivity,label:String)=activity.findViewById<android.view.ViewGroup>(android.R.id.content).descendants
                .filterIsInstance<Button>().firstOrNull{it.isShown && it.text.toString()==label}
            fun pair(name:String,chosen:List<RunSummary>,error:String?=null){
                sc.onActivity{a->
                    val nav=(a.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                    nav.popBackStack(R.id.modeFragment,false);nav.navigate(R.id.comparisonFragment)
                }
                waitFor{
                    var ready=false
                    sc.onActivity{a->
                        a.findViewById<android.view.ViewGroup>(android.R.id.content).descendants.filterIsInstance<RecyclerView>().firstOrNull{it.isShown && it.adapter?.itemCount==rows.size}?.let{list=it;ready=true}
                    }
                    ready
                }
                Thread.sleep(300)
                for(row in chosen){
                    val pos=rows.indexOf(row)
                    sc.onActivity{list.scrollToPosition(pos)}
                    Thread.sleep(230)
                    sc.onActivity{check(list.findViewHolderForAdapterPosition(pos)!!.itemView.performClick())}
                }
                if(name=="batch4")snap("selected4")
                sc.onActivity{check(button(it,"Bandingkan")!!.performClick())}
                waitFor{
                    var shown=false
                    sc.onActivity{a->shown=if(error==null)a.findViewById<android.view.ViewGroup>(android.R.id.content).descendants.any{it.isShown && it.contentDescription=="Pilih hasil lain"} else
                        a.findViewById<android.view.ViewGroup>(android.R.id.content).descendants.filterIsInstance<TextView>().any{it.isShown && it.text.contains(error)}}
                    shown
                }
                val lightMode=androidx.appcompat.app.AppCompatDelegate.getDefaultNightMode()==androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                snap(if(lightMode)"light-"+name else name)
                if(name=="batch4" || name=="batch2" || name=="stream4"){
                    dev.swipe(500,1730,500,305,25)
                    snap((if(lightMode)"light-" else "")+name+"-cost")
                }
                if(lightMode)return
            }
            pair("batch4",families.map{batch(it)})
            pair("batch3",families.take(3).map{batch(it)})
            pair("batch2",families.take(2).map{batch(it,11,"cpsc2018")})
            if(androidx.appcompat.app.AppCompatDelegate.getDefaultNightMode()==androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO)return
            pair("seed4",(11..14).map{batch("gru",it)})
            pair("stream4",families.map{model->rows.first{it.mode=="STREAM" && it.modelId.contains(model)}})
            pair("seedReject",listOf(batch("mobile"),batch("gru",12)),"Seed harus")
            pair("modeReject",listOf(batch("mobile"),rows.first{it.mode=="STREAM"}),"Batch dan Stream")
            pair("sourceReject",listOf(batch("mobile"),batch("gru",11,"sph")),"Hash dataset")
        }
    }
    @Test fun parity(){
        val sc=ActivityScenario.launch(MainActivity::class.java)
        sc.use{
            lateinit var vm:EvaluationViewModel
            sc.onActivity{vm=ViewModelProvider(it)[EvaluationViewModel::class.java]}
            waitFor{vm.state.value.models.size==20 && vm.state.value.hardware!=null}
            for(model in families.take(2)){
                val m=vm.state.value.models.single{it.id.contains(model)&&it.id.endsWith("20261211")}
                val d=vm.state.value.datasets.single{it.id.endsWith("ptbxl")}
                sc.onActivity{a->
                    val nav=(a.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                    nav.popBackStack(R.id.modeFragment,false)
                    vm.chooseMode(ProcessingMode.BATCH)
                    vm.chooseModel(m.id);vm.chooseDataset(d.id);vm.configure(4,"cpu")
                    nav.navigate(R.id.evaluateFragment)
                }
                Thread.sleep(900)
                snap("setup-$model")
                sc.onActivity{a->
                    val s=vm.state.value
                    check(s.threads==4 && s.datasetId==d.id && s.modelId==m.id)
                    val button=a.findViewById<View>(R.id.start)
                    check(button.isEnabled && button.performClick())
                }
                Thread.sleep(3000)
                snap("process-$model")
                waitFor(190000){vm.state.value.temporary!=null && !vm.state.value.busy}
                val run=vm.state.value.temporary!!
                check(run.json.getString("status")=="COMPLETED")
                for(name in listOf("run_result.json","predictions.csv"))File(run.folder,name).copyTo(File(out,"$model-$name"),true)
                snap("completed-$model")
                sc.onActivity{vm.discardResult{}}
                waitFor{!vm.controller.unresolved && !vm.state.value.busy}
            }
        }
    }
    @Test fun cpsc(){
        val sc=ActivityScenario.launch(MainActivity::class.java)
        sc.use{
            lateinit var vm:EvaluationViewModel
            sc.onActivity{vm=ViewModelProvider(it)[EvaluationViewModel::class.java]}
            waitFor{vm.state.value.models.size==20 && vm.state.value.hardware!=null}
            for(m in vm.state.value.models){
                val options=evaluationDatasets(vm.state.value.datasets,m)
                check(options.size==3 && options.all{compatibility(m,it)==null})
            }
            for(model in listOf("cpsc")){

                val m=vm.state.value.models.single{it.id.contains("mobile")&&it.id.endsWith("20261211")}
                val d=vm.state.value.datasets.single{it.id=="d23_local1122_cpsc2018"}
                sc.onActivity{a->
                    val nav=(a.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                    nav.popBackStack(R.id.modeFragment,false)
                    vm.chooseMode(ProcessingMode.BATCH)
                    vm.chooseModel(m.id);vm.chooseDataset("d23_cpsc2018");vm.configure(4,"cpu")
                    nav.navigate(R.id.evaluateFragment)
                }
                Thread.sleep(900)
                check(vm.state.value.datasetId==d.id)
                fun select(name:String){
                    sc.onActivity{a->
                        val picker=a.findViewById<android.widget.Spinner>(R.id.datasetSelect)
                        picker.setSelection((0 until picker.count).single{picker.getItemAtPosition(it).toString().startsWith(name)})
                    }
                    waitFor{vm.state.value.datasetId?.contains(name.lowercase().replace("-",""))==true}
                }
                select("PTB-XL")
                select("CPSC2018")
                snap("setup-$model")
                sc.onActivity{a->
                    val s=vm.state.value
                    check(s.threads==4 && s.datasetId==d.id && s.modelId==m.id)
                    val button=a.findViewById<View>(R.id.start)
                    check(button.isEnabled && button.performClick())
                }
                Thread.sleep(3000)
                snap("process-$model")
                waitFor(190000){vm.state.value.temporary!=null && !vm.state.value.busy}
                val run=vm.state.value.temporary!!
                check(run.json.getString("status")=="COMPLETED")
                for(name in listOf("run_result.json","predictions.csv"))File(run.folder,name).copyTo(File(out,"$model-$name"),true)
                snap("completed-$model")
                sc.onActivity{vm.discardResult{}}
                waitFor{!vm.controller.unresolved && !vm.state.value.busy}
            }
        }
    }
    @Test fun readAndExport()=kotlinx.coroutines.runBlocking {
        val originals=rows.map{it.id}.toSet()
        check(originals.size==76)
        val c=repo.savedRun(batch("gru",11,"cpsc2018").id)
        val records=c.json.getJSONObject("classification").getJSONArray("predictions")
        val record=(0 until records.length()).map{records.getJSONObject(it)}.single{it.getString("record_id")=="A0143"}
        check(record.getInt("window_count")==3)
        for(summary in listOf(batch("mobile"),rows.first{it.mode=="STREAM"})){
            val run=repo.savedRun(summary.id)
            val archive=File(out,summary.mode+".zip")
            repo.exportArchive(run,android.net.Uri.fromFile(archive))
            java.util.zip.ZipFile(archive).use{zip->
                for(f in run.folder.listFiles()!!){
                    val bytes=zip.getInputStream(zip.getEntry(f.name)).use{it.readBytes()}
                    check(bytes.contentEquals(f.readBytes()))
                }
            }
            for(name in listOf("predictions.csv","run_result.json")){
                val dest=File(out,summary.mode+"-"+name)
                repo.export(run,name,android.net.Uri.fromFile(dest))
                check(sha256(dest)==sha256(File(run.folder,name)))
            }
        }
        check(repo.runSummaries().map{it.id}.toSet()==originals)
    }
    @Test fun light(){
        val delegate=androidx.appcompat.app.AppCompatDelegate.getDefaultNightMode()
        try{
            inst.runOnMainSync{androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO)}
            comparisonScreens()
            catalogue()
        }finally{inst.runOnMainSync{androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(delegate)}}
    }
    @Test fun catalogue(){
        ActivityScenario.launch(MainActivity::class.java).use{sc->
            val appearance=if(androidx.appcompat.app.AppCompatDelegate.getDefaultNightMode()==androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO)"light-" else ""
            snap(appearance+"main")
            for((screen,title) in listOf(R.id.modelsFragment to "models",R.id.datasetsFragment to "datasets",R.id.streamFragment to "polar",R.id.historyFragment to "history")){
                sc.onActivity{a->
                    val nav=(a.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                    nav.popBackStack(R.id.modeFragment,false);nav.navigate(screen)
                }
                Thread.sleep(500)
                snap(appearance+title)
            }
            for(row in listOf(batch("mobile"),rows.first{it.mode=="STREAM"})){
                sc.onActivity{a->
                    val nav=(a.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                    val vm=ViewModelProvider(a)[EvaluationViewModel::class.java]
                    vm.openSaved(row.id);nav.navigate(R.id.resultsFragment)
                }
                Thread.sleep(1000)
                val prefix=if(androidx.appcompat.app.AppCompatDelegate.getDefaultNightMode()==androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO)"light-" else ""
                snap(prefix+"detail-"+row.mode)
                fun tap(id:Int){sc.onActivity{check(it.findViewById<View>(id).performClick())}}
                if(row.mode=="BATCH"){
                    tap(R.id.toggleConfusion);snap(prefix+"matrix");tap(R.id.toggleConfusion)
                    tap(R.id.recordsTab);snap(prefix+"predictions")
                }
                tap(R.id.perfTab);snap(prefix+"perf-"+row.mode)
                tap(R.id.togglePerformance);tap(R.id.exportAction)
                sc.onActivity{check(it.findViewById<View>(R.id.exportArchive).isShown)}

            }
        }
    }

    @Test fun uploadsAndSave() = kotlinx.coroutines.runBlocking {
        check(ctx.packageName=="id.ac.ecg.mobileedge.v1")
        val inputs=File(ctx.getExternalFilesDir(null),"d23_phone_targets_20261105/packages").listFiles()!!.filter{it.name.startsWith("U01_")}.sorted()
        check(inputs.size==6)
        val saved=repo.runSummaries().map{it.id}.toSet()
        check(saved.size==76)
        val report=JSONObject()
        val datasetId="uji_fungsi_paket_sah"
        check(repo.datasetItems().none{it.id==datasetId})
        repo.importPackage(android.net.Uri.fromFile(inputs.first()),false)
        val sample=repo.datasetItems().single{it.id==datasetId}
        try{
            for(f in inputs.drop(1)){
                val failure=runCatching{repo.importPackage(android.net.Uri.fromFile(f),false)}.exceptionOrNull()
                check(failure!=null)
                report.put(f.name,failure.message)
            }
            val model=repo.modelItems().single{it.id.contains("mobile") && it.id.endsWith("20261211")}
            val temp=repo.evaluate(model,sample,4,"cpu"){_,_,_->}
            check(temp.id !in saved)
            val id=temp.id
            val savedItem=repo.save(temp,"")
            try{
                val name=savedItem.json.getString("display_name")
                report.put("name",name)
                check(name.matches(Regex("H[0-9]+")))
                check(repo.savedRun(id).id==id)
                val export=File(out,"validation-test.zip")
                repo.exportArchive(savedItem,android.net.Uri.fromFile(export))
                check(export.length()>0)
            }finally{
                check(savedItem.folder==File(ctx.filesDir,"runs/"+id) && id !in saved)
                check(savedItem.folder.deleteRecursively())
            }
        }finally{repo.delete(sample.folder)}
        check(repo.runSummaries().map{it.id}.toSet()==saved && repo.datasetItems().size==5)
        File(out,"uploads.json").writeText(report.toString(2))
    }

}
