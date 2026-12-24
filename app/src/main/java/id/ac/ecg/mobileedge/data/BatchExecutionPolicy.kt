package id.ac.ecg.mobileedge.data

/** Configuration offered by the UI and validated again before interpreter creation. */
object BatchExecutionPolicy {
    fun threadChoices(researchProfile: Boolean, limit: Int): List<Int> =
        (if (researchProfile) listOf(1, 2, 4) else listOf(1, 2, 4, 8)).filter { it <= limit.coerceAtLeast(1) }

    fun rejection(researchProfile: Boolean, threads: Int, backend: String, limit: Int): String? = when {
        researchProfile && backend != "cpu" -> "Model profil penelitian hanya mendukung backend CPU."
        backend !in listOf("cpu", "nnapi") -> "Backend inferensi tidak didukung."
        threads !in threadChoices(researchProfile, limit) ->
            "Pilih jumlah thread CPU: ${threadChoices(researchProfile, limit).joinToString(", ")}."
        else -> null
    }
}
