package id.ac.ecg.mobileedge.test

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import id.ac.ecg.mobileedge.data.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Test
import java.io.File
import java.util.UUID

class SeedMainResultsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun seed() = runBlocking {
        check(context.packageName == "id.ac.ecg.mobileedge.v1")
        val repo = EvaluationRepository(context)
        val root = File(context.getExternalFilesDir(null),"seed_results")
        val index = JSONObject(File(root,"index.json").readText())
        val packages = index.getJSONObject("packages")
        val runs = index.getJSONObject("runs")
        check(runs.length()==76 && packages.length()==25)
        val smoke = repo.datasetItems().singleOrNull { it.id == "uji_fungsi_paket_sah" }
        if(smoke!=null && repo.runSummaries().none{it.datasetId==smoke.id}) repo.delete(smoke.folder)
        val present=repo.modelItems().map{"model_"+it.id+".zip"}+repo.datasetItems().map{"data_"+it.id+".zip"}
        for(name in packages.keys()){
            require(name.matches(Regex("(model|data)_[a-zA-Z0-9_]+[.]zip")))
            if(name !in present) repo.importPackage(Uri.fromFile(File(root,name)), name.startsWith("model_"))
        }
        val models=repo.modelItems()
        val datasets=repo.datasetItems()
        check(models.size==20 && datasets.size==5)
        models.forEach{verifyHash(packages.getString("model_"+it.id+".zip"),sha256(File(it.folder,"model.tflite")))}
        datasets.forEach{verifyHash(packages.getString("data_"+it.id+".zip"),it.actualHash())}
        check(datasets.map{it.metadata.getString("sha256")}.distinct().size==3)
        for(id in runs.keys()){
            check(UUID.fromString(id).toString()==id)
            val from = File(root,id)
            val dest = File(context.filesDir,"runs/"+id)
            val hashes = runs.getJSONObject(id)
            check(hashes.has("run_result.json") && hashes.has("predictions.csv"))
            val staging=File(context.cacheDir,"main-"+UUID.randomUUID())
            if(!dest.exists()) check(staging.mkdir())
            for(name in hashes.keys()){
                check(name in setOf("run_result.json","predictions.csv","events.jsonl","raw_ecg.csv","context_ecg.csv"))
                val file=if(dest.exists()) File(dest,name) else File(from,name).copyTo(File(staging,name))
                verifyHash(hashes.getString(name),sha256(file))
            }
            if(!dest.exists())check(staging.renameTo(dest))
        }
        File(context.cacheDir,"result_headers_v1").deleteRecursively()
        check(repo.runSummaries().map{it.id}.toSet()==runs.keys().asSequence().toSet())
        Unit
    }
}

class OpenAllMainResultsTest {
    @Test fun openAll() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        check(ctx.packageName=="id.ac.ecg.mobileedge.v1")
        val repo=EvaluationRepository(ctx)
        val ds=repo.datasetItems()
        ds.forEach{verifyHash(it.metadata.getString("sha256"),it.actualHash())}
        var batch=0
        var stream=0
        for(summary in repo.runSummaries()){
            val r=repo.savedRun(summary.id)
            check(r.json.getString("run_id")==summary.id && File(r.folder,"predictions.csv").isFile)
            if(summary.mode=="BATCH"){
                val d=ds.single{it.id==summary.datasetId && it.metadata.getString("sha256")==r.json.getJSONObject("dataset_metadata").getString("sha256")}
                val predictions=r.json.getJSONObject("classification").getJSONArray("predictions")
                check(predictions.length()==d.count)
                val labels=Csv.labels(File(d.folder,"labels.csv"),d.classes,d.count)
                check(labels.first().id==predictions.getJSONObject(0).getString("record_id"))
                check(d.openReader().use{it.sample(0)}.isNotEmpty())
                batch++
            } else {
                check(r.json.getJSONArray("windows").length()>0 && File(r.folder,"raw_ecg.csv").isFile)
                stream++
            }
        }
        check(batch==60 && stream==16)
    }
}
