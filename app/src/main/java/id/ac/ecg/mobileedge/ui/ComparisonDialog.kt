package id.ac.ecg.mobileedge.ui
import id.ac.ecg.mobileedge.R

import android.content.Context
import android.view.*
import android.graphics.Typeface
import android.widget.*
import androidx.core.widget.TextViewCompat
import id.ac.ecg.mobileedge.ui.BlurDialogBuilder as MaterialAlertDialogBuilder
import id.ac.ecg.mobileedge.data.*
import org.json.JSONObject
import java.util.Locale

object ComparisonDialog {
    /** Both protocols time one whole record per step. Only the timing harness differs. */
    private val recordProtocols=setOf("d23_batch_session_ui_v1","d23_thread_profile_v1")
    private fun protocol(j:JSONObject)=j.optJSONObject("measurement_details")?.optString("measurement_protocol").orEmpty()
    /** True when Batch results mix the two record-level timing protocols (ResNet on SPH/CPSC2018). */
    fun mixedProtocol(rows:List<JSONObject>):Boolean{
        val all=rows.map(::protocol)
        return rows.all{it.optString("mode")=="BATCH"} && all.distinct().size>1 && all.all{it in recordProtocols}
    }
    fun identity(j: JSONObject): ComparisonIdentity {
        val dataset=j.getJSONObject("dataset_metadata");val config=j.getJSONObject("config")
        val details=j.optJSONObject("measurement_details")
        val device=j.optJSONObject("device_metadata")
        return ComparisonIdentity(dataset.optString("sha256"),dataset.getJSONArray("class_labels_ordered").strings(),
            config.getInt("threads"),config.getString("delegate"),details?.optString("measurement_protocol")?:"",
            device?.optString("model")?:"",details?.optString("native_runtime_version")?:"")
    }
    fun choose(context: Context, runs: List<RunItem>) {
        val selected=BooleanArray(runs.size)
        val dialog=MaterialAlertDialogBuilder(context).setTitle("Bandingkan 2–4 hasil")
            .setMultiChoiceItems(runs.map{"${resultTitle(it.json)}\n${resultSource(it.json)} · ${resultMoment(it.json)}"}.toTypedArray(),selected){_,i,value->selected[i]=value}
            .setPositiveButton("Bandingkan",null).setNegativeButton("Tutup",null).create()
        dialog.setOnShowListener{dialog.getButton(-1).setOnClickListener{
            val chosen=runs.filterIndexed{i,_->selected[i]}
            val reason=runCatching{rejection(chosen)}.getOrElse{"Identitas hasil tidak lengkap: ${it.message}"}
            if(reason!=null)MaterialAlertDialogBuilder(context).setTitle("Hasil tidak dapat dipasangkan").setMessage(reason).setPositiveButton("OK",null).show()
            else {dialog.dismiss();MaterialAlertDialogBuilder(context).setTitle("Perbandingan").setView(table(context,chosen)).setPositiveButton("Tutup",null).show()}
        }};dialog.show()
    }
    // Each subset has the same anchor. The locked validator checks equality of all fields.
    fun rejection(runs:List<RunItem>):String? {
        if(runs.size !in 2..4) return "Pilih 2 sampai 4 hasil."
        val rows=runs.map{it.json}
        if(rows.map{it.getString("run_id")}.distinct().size!=runs.size) return "Pilih hasil yang berbeda."
        val modes=rows.map{it.getString("mode")}
        if(modes.distinct().size!=1) return "Batch dan Stream tidak dapat dipasangkan."
        if(modes.first() !in setOf("BATCH","STREAM"))return "Mode tidak dikenal."
        if(rows.any{it.optString("status")!="COMPLETED"})return "Sesi tidak lengkap tidak dapat dipasangkan."
        val stream=modes.first()=="STREAM"
        if(stream){
            val configs=rows.map{j->
                val s=j.getJSONObject("stream")
                listOf("profile","condition","target_active_ms","sensor_id","window_ms","stride_ms").map{
                    require(!s.isNull(it) && s.getString(it).isNotBlank())
                    s.getString(it)
                } + j.getString("dataset_id")
            }
            if(configs.distinct().size!=1)return "Profil, kondisi, sensor, atau durasi Stream berbeda."
        }
        // Record-level Batch timing exists in two harness versions. Classification is unaffected,
        // so these pairs are allowed and the table withholds timing winners instead.
        val shared=if(mixedProtocol(rows))"record_timing" else null
        val identities=rows.map{j->identity(j).let{
            when{stream->it.copy(datasetHash="a".repeat(64));shared!=null->it.copy(protocol=shared);else->it}
        }}
        identities.drop(1).forEach { item ->
            BatchComparison.rejection(listOf(identities.first(),item))?.let{return it}
        }
        val models=rows.map{it.getString("model_id")}
        val families=models.map{ modelTitle(it,false) }
        if(families.any{it=="Model lain"})return "Arsitektur model tidak dikenali."
        val seeds=models.map{modelSeedFor(it) ?: return "Seed model tidak tersedia."}
        val distinctModels=families.distinct().size
        val distinctSeeds=seeds.distinct().size
        if(distinctModels==1 && distinctSeeds!=runs.size)
            return "Pilih seed berbeda untuk setiap hasil dari satu model."
        if(distinctModels>1){
            if(distinctSeeds!=1)
                return "Seed harus sama untuk model berbeda. Untuk membandingkan seed, pilih satu arsitektur."
            if(distinctModels!=runs.size)
                return "Pilih satu hasil untuk setiap model pada seed yang sama."
        }
        return null
    }

    // Avoid false winners for incomplete measurements. Exact ties share the mark.
    fun winners(values:List<Double>,higher:Boolean):Set<Int>{
        if(values.size<2 || values.any{!it.isFinite() || it<0})return emptySet()
        val best=if(higher)values.maxOrNull() else values.minOrNull()
        return values.indices.filter{values[it]==best}.toSet()
    }

    private fun shortName(id:String)=modelTitle(id,false).substringBefore(" (")
        .replace("ResNet18-1D","ResNet18").replace("MobileNetV2-1D","MobileNet")

    /**
     * Laguna table: one fixed grid with a metric column and 2–4 value columns of equal width.
     * Values shrink to fit instead of wrapping or stacking, so 3–4 results stay in one row.
     */
    fun table(context:Context,runs:List<RunItem>):android.view.View {
        val rows=runs.map{it.json}
        val first=rows.first()
        val stream=first.optString("mode")=="STREAM"
        val names=rows.map{shortName(it.getString("model_id"))}
        val seeds=rows.map{modelSeedFor(it.getString("model_id"))!!}
        val n=rows.size
        val sharedSeed=seeds.distinct().size==1
        val sameModel=names.distinct().size==1
        val mixed=mixedProtocol(rows)
        val locale=Locale.forLanguageTag("id-ID")
        val body=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL}
        val origin=if(stream)"Polar H10 · "+first.getJSONObject("stream").getString("condition") else resultSource(first).substringBefore(" ·")
        val config=first.getJSONObject("config")
        val records=if(stream)null else first.optJSONObject("performance")?.optInt("n_inferences")?.takeIf{it>0}
        body.addView(TextView(context).apply{
            text=origin;textSize=18f;setTypeface(typeface,Typeface.BOLD);setTextColor(context.tone(R.color.text))
            setPadding(0,context.dp(6),0,0)
        })
        body.addView(TextView(context).apply{
            text=listOfNotNull(records?.let{"$it rekaman"},if(sameModel)names.first() else null,
                if(sharedSeed)"Seed ${seeds.first()}" else null,executionSummary(config.getString("delegate"),config.getInt("threads"))).joinToString(" · ")
            textSize=13f;setTextColor(context.tone(R.color.muted));setPadding(0,context.dp(3),0,context.dp(12))
        })
        if(mixed)body.addView(TextView(context).apply{
            text="Protokol pengukuran waktu berbeda antarhasil. Metrik klasifikasi dan ukuran model dapat dibandingkan langsung; angka waktu dan sumber daya ditampilkan tanpa sorotan terbaik."
            textSize=12f;setTextColor(context.tone(R.color.yellow));setLineSpacing(context.dp(2).toFloat(),1f)
            rounded(androidx.core.graphics.ColorUtils.setAlphaComponent(context.tone(R.color.yellow),28),14)
            setPadding(context.dp(12),context.dp(10),context.dp(12),context.dp(10))
        },LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=context.dp(10)})
        val card=LinearLayout(context).apply{
            orientation=LinearLayout.VERTICAL;rounded(context.tone(R.color.card),22)
            setPadding(context.dp(if(n>=4)10 else 14),context.dp(6),context.dp(if(n>=4)10 else 14),context.dp(14))
        }
        body.addView(card,LinearLayout.LayoutParams(-1,-2))
        // Wider first column for 2 results, narrower as columns are added.
        val labelWeight=when(n){2->1.6f;3->1.3f;else->1.1f}
        val valueSize=when(n){2->14;3->13;else->12}
        fun cell(value:String,header:Boolean,win:Boolean,first:Boolean,lines:Int):TextView=TextView(context).apply{
            text=value;fontFeatureSettings="tnum";maxLines=lines;includeFontPadding=false
            gravity=Gravity.CENTER_VERTICAL or (if(first)Gravity.START else Gravity.END)
            setTextColor(context.tone(when{win->R.color.accent;first&&!header->R.color.muted;else->R.color.text}))
            if(!first||header)setTypeface(typeface,Typeface.BOLD)
            if(first){textSize=if(n>=4)11.5f else 12.5f;ellipsize=android.text.TextUtils.TruncateAt.END}
            else TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this,8,valueSize,1,android.util.TypedValue.COMPLEX_UNIT_SP)
            if(win)rounded(context.tone(R.color.tint),9)
            setPadding(if(first)0 else context.dp(4),context.dp(4),if(first)context.dp(4) else context.dp(if(win)6 else 2),context.dp(4))
        }
        fun line(label:String,cells:List<String>,best:Set<Int> = emptySet(),header:Boolean=false){
            if(!header)card.addView(View(context).apply{setBackgroundColor(context.tone(R.color.border))},LinearLayout.LayoutParams(-1,1))
            val row=LinearLayout(context).apply{gravity=Gravity.CENTER_VERTICAL;isBaselineAligned=false;minimumHeight=context.dp(if(header)44 else 40)}
            row.addView(cell(label,header,false,true,2),LinearLayout.LayoutParams(0,-2,labelWeight))
            cells.forEachIndexed{i,value->
                val win=i in best
                row.addView(cell(value,header,win,false,if(header)2 else 1).apply{
                    contentDescription=if(header)value.replace("\n"," ") else names[i]+", seed "+seeds[i]+", "+label+", "+value+if(win)", terbaik" else ""
                },LinearLayout.LayoutParams(0,context.dp(if(header)40 else 30),1f).apply{marginStart=context.dp(if(n>=4)2 else 4)})
            }
            card.addView(row,LinearLayout.LayoutParams(-1,-2))
        }
        val headings=rows.indices.map{i->when{
            !sharedSeed && sameModel->"Seed\n"+seeds[i]
            else->names[i]
        }}
        line("Metrik",headings,header=true)
        val recordTiming=rows.all{protocol(it) in recordProtocols}
        fun metric(label:String,key:String,high:Boolean=false,field:String="performance",unit:String="",timing:Boolean=false){
            val values=rows.map{it.optJSONObject(field)?.optDouble(key,Double.NaN)?:Double.NaN}
            val separate=unit.isNotEmpty() && unit!="%"
            fun format(v:Double,d:Int):String=when{
                !v.isFinite() || v<0 -> "—"
                key in setOf("n_inferences","skipped_slots")->v.toInt().toString()
                else -> String.format(locale,"%."+d+"f",when{
                    field=="classification"->v*100
                    key=="model_size_bytes"->v/1048576
                    else->v
                })+(if(separate)"" else unit)
            }
            val digits=(2..5).firstOrNull{d->values.map{format(it,d)}.distinct().size==values.distinct().size}?:5
            line(label+if(separate)" (${unit.trim()})" else "",values.map{format(it,digits)},if(mixed&&timing)emptySet() else winners(values,high))
        }
        if(!stream){
            metric("Accuracy","accuracy",true,"classification","%")
            metric("Macro-F1","macro_f1",true,"classification","%")
            metric("Macro Precision","macro_precision",true,"classification","%")
            metric("Macro Recall","macro_recall",true,"classification","%")
        }else{
            metric("Slot selesai","n_inferences",true)
            metric("Slot terlewat","skipped_slots",false,"stream")
        }
        val timing=if(recordTiming)"rekaman" else if(stream)"jendela" else "inferensi"
        metric("Median","median_latency_ms",unit=" ms",timing=true)
        metric("p95","p95_latency_ms",unit=" ms",timing=true)
        metric("Throughput","throughput_per_sec",true,unit="/s",timing=true)
        metric("CPU rata-rata","mean_cpu_capacity_percent",unit="%",timing=true)
        metric("PSS rata-rata","mean_ram_mb",unit=" MiB",timing=true)
        metric("Peak PSS","peak_ram_mb",unit=" MiB",timing=true)
        metric("Ukuran model","model_size_bytes",unit=" MiB")
        fun note(text:String)=card.addView(TextView(context).apply{
            this.text=text;textSize=12f;setTextColor(context.tone(R.color.muted));setLineSpacing(context.dp(2).toFloat(),1f)
            setPadding(context.dp(2),context.dp(12),context.dp(2),0)
        })
        note("Angka yang disorot adalah nilai terbaik pada setiap baris; nilai seri disorot bersama. Median dan p95 diukur per $timing; Throughput dalam $timing per detik.")
        if(stream)note("Sinyal tiap sesi berbeda. Slot selesai menunjukkan kontinuitas. Accuracy memerlukan label acuan.")
        return body
    }
}
