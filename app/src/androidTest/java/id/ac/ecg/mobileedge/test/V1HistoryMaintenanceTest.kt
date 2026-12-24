package id.ac.ecg.mobileedge.test

import android.content.Context
import androidx.core.view.descendants
import androidx.test.platform.app.InstrumentationRegistry
import id.ac.ecg.mobileedge.data.EvaluationRepository
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Local maintenance for V1. Never touches model, dataset or pending session directories. */
class V1HistoryMaintenanceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val app = "id.ac.ecg.mobileedge.v1"
    private val runs = File(context.filesDir, "runs")
    private val date = InstrumentationRegistry.getArguments().getString("job").orEmpty()
    private val workspace: File
        get() {
            require(context.packageName == app && date.matches(Regex("backup_[0-9]{8}_[0-9]{6}")))
            return File(requireNotNull(context.getExternalFilesDir(null)), date)
        }

    private fun safeId(id: String): String {
        require(id.matches(Regex("[A-Za-z0-9_-][A-Za-z0-9_.-]*"))) { "Invalid run folder: $id" }
        return id
    }

    private fun fileDigest(file: File): String = file.inputStream().buffered().use { input ->
        val sha = MessageDigest.getInstance("SHA-256")
        val chunk = ByteArray(1 shl 16)
        while (true) {
            val n = input.read(chunk)
            if (n == -1) break
            sha.update(chunk, 0, n)
        }
        sha.digest().joinToString("") { "%02x".format(it) }
    }

    private fun folders(): List<File> {
        require(runs.isDirectory)
        return requireNotNull(runs.listFiles()).sortedBy { it.name }.onEach {
            require(it.isDirectory && it.canonicalFile.parentFile == runs.canonicalFile)
            safeId(it.name)
        }
    }

    private fun files(folder: File) = folder.walkTopDown().filter { it.isFile }
        .sortedBy { it.relativeTo(folder).invariantSeparatorsPath }

    private fun hashes(folder: File) = JSONObject().apply {
        for(file in files(folder)) put(file.relativeTo(folder).invariantSeparatorsPath, fileDigest(file))
    }

    @Test fun backup() {
        val output = workspace
        check(output.mkdirs()) { "Use a new backup ID" }
        val before = EvaluationRepository(context).runSummaries().map { it.id }.toSet()
        val results = JSONArray()
        ZipOutputStream(File(output, "V1_RIWAYAT_LENGKAP.zip").outputStream().buffered()).use { archive ->
            for (folder in folders()) {
                val fileHashes = hashes(folder)
                archive.putNextEntry(ZipEntry("runs/" + folder.name + "/"))
                archive.closeEntry()
                for (file in files(folder)) {
                    archive.putNextEntry(ZipEntry("runs/" + folder.name + "/" + file.relativeTo(folder).invariantSeparatorsPath))
                    file.inputStream().use { it.copyTo(archive) }
                    archive.closeEntry()
                }
                check(hashes(folder).similarTo(fileHashes)) { "Run changed during backup" }
                results.put(JSONObject().put("id", folder.name).put("visible", folder.name in before).put("files", fileHashes))
            }
        }
        check(results.length() == folders().size)
        val index = JSONObject().put("app", app).put("visible_count", before.size).put("runs", results)
        File(output, "BACKUP_INDEX.json").writeText(index.toString(2))
    }

    private fun JSONObject.similarTo(other: JSONObject): Boolean =
        keys().asSequence().toSet() == other.keys().asSequence().toSet() && keys().asSequence().toSet().all { getString(it) == other.getString(it) }

    private val staged: File get() = File(context.filesDir, "$date.quarantine")

    private data class Plan(val inventory: Map<String, JSONObject>, val keep: Set<String>, val archiveSha: String) {
        val remove: Set<String> get() = inventory.keys - keep
    }

    private fun readPlan(): Plan {
        val index = JSONObject(File(workspace, "BACKUP_INDEX.json").readText())
        val request = JSONObject(File(workspace, "CLEANUP_PLAN.json").readText())
        require(index.getString("app") == app && request.getString("app") == app && request.getString("job") == date)
        require(request.getString("index_sha256") == fileDigest(File(workspace, "BACKUP_INDEX.json")))
        val digest = request.getString("archive_sha256")
        require(digest == fileDigest(File(workspace, "V1_RIWAYAT_LENGKAP.zip")))
        val array = index.getJSONArray("runs")
        val inventory = (0 until array.length()).associate { i ->
            val row = array.getJSONObject(i)
            safeId(row.getString("id")) to row.getJSONObject("files")
        }
        check(inventory.size == array.length())
        fun ids(key: String): Set<String> {
            val list = request.getJSONArray(key)
            return (0 until list.length()).map { safeId(list.getString(it)) }.toSet()
                .also { require(it.size == list.length()) }
        }
        return Plan(inventory, ids("keep"), digest).also {
            require(it.keep.isNotEmpty() && it.remove.isNotEmpty())
            require(it.remove == ids("remove") && it.keep.all(inventory::containsKey))
        }
    }

    private fun verifyCurrent(plan: Plan, ids: Set<String>) {
        val current = folders()
        check(current.map { it.name }.toSet() == ids) { "Run inventory changed" }
        for (folder in current) {
            check(hashes(folder).similarTo(plan.inventory.getValue(folder.name))) {
                "Run contents changed: " + folder.name
            }
        }
    }

    @Test fun stageCleanup() {
        val plan = readPlan()
        verifyCurrent(plan, plan.inventory.keys)
        check(staged.mkdirs())
        val moved = mutableListOf<String>()
        try {
            for (id in plan.remove) {
                check(File(runs, id).renameTo(File(staged, id))) { "Cannot move run $id" }
                moved += id
            }
            verifyCurrent(plan, plan.keep)
            val actual = EvaluationRepository(context).runSummaries().map { it.id }.toSet()
            check(actual == plan.keep) { "Unexpected visible results" }
            File(workspace, "CLEANUP_STAGE.json").writeText(
                JSONObject().put("visible", JSONArray(actual.sorted())).put("staged", JSONArray(moved)).toString(2)
            )
        } catch (error: Throwable) {
            val restored = moved.asReversed().map { File(staged, it).renameTo(File(runs, it)) }.all { it }
            if (restored) staged.delete()
            throw error
        }
    }

    @Test fun finalizeCleanup() {
        val plan = readPlan()
        require(staged.isDirectory && staged.canonicalFile.parentFile == context.filesDir.canonicalFile)
        verifyCurrent(plan, plan.keep)
        val quarantine = requireNotNull(staged.listFiles())
        check(quarantine.map { it.name }.toSet() == plan.remove)
        for (folder in quarantine) {
            check(folder.isDirectory && folder.canonicalFile.parentFile == staged.canonicalFile)
            check(hashes(folder).similarTo(plan.inventory.getValue(folder.name)))
        }
        check(staged.deleteRecursively()) { "Cannot finish removing the staged results" }
        verifyCurrent(plan, plan.keep)
        File(workspace, "CLEANUP_COMPLETE.json").writeText(JSONObject()
            .put("visible", JSONArray(plan.keep.sorted())).put("removed", JSONArray(plan.remove.sorted()))
            .put("archive_sha256", plan.archiveSha).toString(2))
    }


    @Test fun captureHistory() {
        val plan = readPlan()
        val repo = EvaluationRepository(context)
        val summaries = repo.runSummaries()
        check(summaries.map { it.id }.toSet() == plan.keep)
        val device = androidx.test.uiautomator.UiDevice.getInstance(instrumentation)
        val output = File(workspace, "screenshot").apply { mkdirs() }
        val shotIds = JSONObject()
        fun capture(name: String, ready: String, selected: List<String> = emptyList()) {
            check(device.wait(androidx.test.uiautomator.Until.hasObject(androidx.test.uiautomator.By.text(ready)), 15000)) {
                "Screen did not show $ready"
            }
            Thread.sleep(400)
            check(device.currentPackageName == app)
            check(device.takeScreenshot(File(output, "$name.png")))
            device.dumpWindowHierarchy(File(output, "$name.xml"))
            shotIds.put(name, JSONArray(selected))
        }
        fun click(label: String) {
            val view = device.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.text(label)), 12000)
            checkNotNull(view) { "Missing $label" }.click()
        }
        androidx.test.core.app.ActivityScenario.launch(id.ac.ecg.mobileedge.MainActivity::class.java).use { scenario ->
            fun open(destination: Int) {
                scenario.onActivity { a ->
                    val host = a.supportFragmentManager.findFragmentById(id.ac.ecg.mobileedge.R.id.nav_host)
                        as androidx.navigation.fragment.NavHostFragment
                    host.navController.popBackStack(id.ac.ecg.mobileedge.R.id.modeFragment, false)
                    host.navController.navigate(destination)
                }
            }
            open(id.ac.ecg.mobileedge.R.id.historyFragment)
            capture("01_Riwayat_Semua", summaries.size.toString() + " hasil")
            click("Batch")
            capture("02_Riwayat_Batch", summaries.count { it.mode == "BATCH" }.toString() + " hasil")
            click("Stream")
            capture("03_Riwayat_Stream_Polar_H10", summaries.count { it.mode == "STREAM" }.toString() + " hasil")

            fun compare(name: String, chosen: List<id.ac.ecg.mobileedge.data.RunSummary>) {
                open(id.ac.ecg.mobileedge.R.id.comparisonFragment)
                check(device.wait(androidx.test.uiautomator.Until.hasObject(androidx.test.uiautomator.By.text("0/4 dipilih")), 12000))
                lateinit var list: androidx.recyclerview.widget.RecyclerView
                scenario.onActivity { a ->
                    list = a.findViewById<android.view.ViewGroup>(android.R.id.content).descendants
                        .filterIsInstance<androidx.recyclerview.widget.RecyclerView>().single()
                    check(list.adapter?.itemCount == summaries.size)
                }
                for (row in chosen) {
                    val pos = summaries.indexOf(row)
                    scenario.onActivity { list.scrollToPosition(pos) }
                    device.waitForIdle()
                    scenario.onActivity { check(list.findViewHolderForAdapterPosition(pos)!!.itemView.performClick()) }
                }
                click("Bandingkan")
                capture(name, "Perbandingan", chosen.map { it.id })
            }
            for ((target, label) in listOf("ptbxl" to "PTB_XL", "sph" to "SPH")) {
                val chosen = summaries.filter { it.mode == "BATCH" && it.datasetId.endsWith(target) &&
                    it.modelId.endsWith("_s20261211") }
                check(chosen.size == 2)
                compare("Komparasi_$label", chosen)
            }
            val stream = summaries.filter { it.mode == "STREAM" }
            val chosen = stream.asSequence().flatMap { a ->
                stream.asSequence().filter { it.modelId != a.modelId }.map { listOf(a,it) }
            }.first { pair ->
                id.ac.ecg.mobileedge.ui.ComparisonDialog.rejection(repo.comparisonRuns(pair.map { it.id })) == null
            }
            compare("Komparasi_Polar_H10", chosen)
            File(workspace, "SCREENSHOT_INDEX.json").writeText(shotIds.toString(2))
        }
    }

}
