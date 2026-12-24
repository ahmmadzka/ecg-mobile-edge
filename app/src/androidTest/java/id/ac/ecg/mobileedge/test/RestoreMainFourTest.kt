package id.ac.ecg.mobileedge.test

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import id.ac.ecg.mobileedge.data.*
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import java.io.File
import java.util.UUID

class RestoreMainFourTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val work: File
        get() {
            check(context.packageName == "id.ac.ecg.mobileedge.v1")
            return File(requireNotNull(context.getExternalFilesDir(null)), "restore_main_4").apply { mkdirs() }
        }
    private val repo by lazy { EvaluationRepository(context) }

    private fun catalogue(extras: JSONObject = JSONObject()): JSONObject {
        return extras.put("models", JSONArray(repo.modelItems().map {
            JSONObject().put("id", it.id).put("sha256", sha256(File(it.folder,"model.tflite")))
        })).put("datasets", JSONArray(repo.datasetItems().map {
            JSONObject().put("id",it.id).put("sha256",it.metadata.getString("sha256")).put("records",it.count)
        })).put("runs", JSONArray(repo.runSummaries().map {
            JSONObject().put("id",it.id).put("model",it.modelId).put("dataset",it.datasetId).put("mode",it.mode)
        }))
    }

    @Test fun inspect() {
        File(work,"inventory.json").writeText(catalogue().toString(2))
    }

    @Test fun auditFullDatasets() {
        val snapshot = catalogue()
        snapshot.put("datasets", JSONArray(repo.datasetItems().map { dataset ->
            val files = JSONObject()
            dataset.folder.listFiles().orEmpty().filter { it.isFile }.forEach {
                files.put(it.name, sha256(it))
            }
            verifyHash(dataset.metadata.getString("sha256"), dataset.actualHash())
            JSONObject().put("id",dataset.id).put("files",files)
        }))
        val runsRoot = File(context.filesDir,"runs")
        snapshot.put("runs", JSONArray(repo.runSummaries().map { run ->
            JSONObject().put("id",run.id).put("files",JSONObject().put(
                "run_result.json",sha256(File(runsRoot,run.id+"/run_result.json"))))
        }))
        File(work,"KATALOG_AUDIT_KOHORT.json").writeText(snapshot.toString(2))
    }

    @Test fun restore() = runBlocking {
        val plan = JSONObject(File(work,"plan.json").readText())
        val staged = File(context.cacheDir,"restore-input-"+UUID.randomUUID()).apply{mkdirs()}
        java.util.zip.ZipFile(File(work,"payload.zip")).use { zip ->
            for (entry in zip.entries()) {
                val parts=entry.name.split('/')
                require(!entry.isDirectory && parts.all{it.matches(Regex("[A-Za-z0-9_][A-Za-z0-9_.-]*"))})
                require((parts[0]=="packages" && parts.size==2) || (parts[0]=="runs" && parts.size==3))
                File(staged,entry.name).apply {
                    require(parentFile!!.isDirectory || parentFile!!.mkdirs())
                    zip.getInputStream(entry).use { source -> outputStream().use { source.copyTo(it) } }
                }
            }
        }
        val packagePlans = plan.getJSONArray("packages")
        for (i in 0 until packagePlans.length()) {
            val p = packagePlans.getJSONObject(i)
            val id=p.getString("id")
            require(id.matches(Regex("[A-Za-z0-9_-]+")))
            val model=p.getBoolean("model")
            val present=if(model)repo.modelItems().any{it.id==id} else repo.datasetItems().any{it.id==id}
            if(!present) {
                val file=File(staged,"packages/"+p.getString("file"))
                repo.importPackage(Uri.fromFile(file),model)
            }
            val sha=if(model)sha256(File(repo.modelItems().single{it.id==id}.folder,"model.tflite"))
                else repo.datasetItems().single{it.id==id}.actualHash()
            verifyHash(p.getString("sha256"),sha)
        }
        val source=plan.getJSONObject("runs")
        val paths=source.keys().asSequence().sorted().toList()
        val runsRoot=File(context.filesDir,"runs")
        val datasets=repo.datasetItems().associateBy{it.id}
        val modelHashes=repo.modelItems().map{it.metadata.getString("sha256")}.toSet()
        val loaded=mutableListOf<Pair<File,File>>()
        var existing=0
        for(id in paths){
            check(UUID.fromString(id).toString()==id)
            val original=File(staged,"runs/$id")
            val target=File(runsRoot,id)
            val files=source.getJSONObject(id)
            val dest=if(target.exists()) target else original
            val wanted=JSONObject(File(original,"run_result.json").readText())
            val actual=JSONObject(File(dest,"run_result.json").readText())
            check(actual.getString("run_id")==id && actual.getString("status")=="COMPLETED")
            check(actual.getJSONObject("model_metadata").getString("sha256") in modelHashes)
            if(actual.getString("mode")=="BATCH"){
                val d=datasets.getValue(actual.getString("dataset_id"))
                check(d.metadata.getString("sha256")==actual.getJSONObject("dataset_metadata").getString("sha256"))
                check(actual.getJSONObject("classification").getJSONArray("predictions").length()==d.count)
            }else{
                check(actual.getString("dataset_id")=="Polar H10" && actual.getJSONArray("windows").length()>0)
                check(File(dest,"raw_ecg.csv").isFile)
            }
            for(name in files.keys()){
                require(name in setOf("run_result.json","predictions.csv","events.jsonl","raw_ecg.csv","context_ecg.csv"))
                val observed=sha256(File(dest,name))
                val expected=files.getString(name)
                if(name=="run_result.json" && target.exists() && observed!=expected) {
                    for(field in listOf("display_name","saved_at")){
                        wanted.remove(field); actual.remove(field)
                    }
                    check(wanted.toString()==actual.toString()) { "Existing run differs: $id" }
                } else verifyHash(expected,observed)
            }
            if(target.exists())existing++ else loaded.add(original to target)
        }
        for((original,target) in loaded){
            val stage=File(runsRoot.parentFile,"restore-"+UUID.randomUUID())
            check(original.copyRecursively(stage,overwrite=false))
            check(stage.renameTo(target))
        }
        val all=repo.runSummaries().map{it.id}.toSet()
        check(all.containsAll(paths))
        check(staged.deleteRecursively())
        File(work,"RESTORE_COMPLETE.json").writeText(catalogue(JSONObject()
            .put("requested",paths.size).put("existing",existing).put("restored",loaded.size)).toString(2))
    }
}




