package id.ac.ecg.mobileedge.ui

import id.ac.ecg.mobileedge.data.*
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import id.ac.ecg.mobileedge.R
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** In-app appearance choice. Stored apart from the catalogue; it only changes colours. */
internal object ThemeChoice{
 private const val FILE="tampilan_v1";private const val KEY="tema"
 val labels=listOf("Ikuti sistem","Terang","Gelap")
 private val modes=intArrayOf(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO,androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES)
 fun index(context:Context)=context.getSharedPreferences(FILE,Context.MODE_PRIVATE).getInt(KEY,0).coerceIn(0,2)
 fun apply(context:Context){androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(modes[index(context)])}
 fun choose(context:Context,index:Int){context.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putInt(KEY,index.coerceIn(0,2)).apply();apply(context)}
}
internal fun Context.dp(value:Int)=(value*resources.displayMetrics.density).toInt()
internal fun Context.tone(id:Int)=ContextCompat.getColor(this,id)
internal fun View.rounded(fill:Int,corner:Int=16,border:Int?=null){background=GradientDrawable().apply{setColor(fill);cornerRadius=context.dp(corner).toFloat();border?.let{setStroke(context.dp(1),it)}}}
internal fun LinearLayout.label(value:String,size:Float=14f):TextView=TextView(context).also{
 it.text=value;it.textSize=if(size>=25f)22f else size;it.setTextColor(context.tone(if(size>=18)R.color.text else R.color.muted));if(size>=18)it.setTypeface(it.typeface,Typeface.BOLD)
 it.setPadding(0,context.dp(5),0,context.dp(7));addView(it)
}
internal fun LinearLayout.action(value:String,primary:Boolean=false,accent:Int=R.color.accent,click:()->Unit):MaterialButton=MaterialButton(context).also{
 it.text=value;it.isAllCaps=false;it.minHeight=context.dp(48);it.cornerRadius=context.dp(26);it.textSize=14f;it.letterSpacing=0f;it.setTypeface(it.typeface,Typeface.BOLD)
 val destructive=value.startsWith("Buang")||value.startsWith("Hentikan")
 it.backgroundTintList=ColorStateList.valueOf(context.tone(if(primary)accent else R.color.bg))
 it.setTextColor(context.tone(if(primary)R.color.on_accent else if(destructive)R.color.error else R.color.accent))
 it.setPadding(context.dp(10),0,context.dp(10),0)
 it.strokeWidth=if(primary)0 else context.dp(1)
 it.strokeColor=ColorStateList.valueOf(if(destructive)androidx.core.graphics.ColorUtils.setAlphaComponent(context.tone(R.color.error),110) else context.tone(R.color.border))
 // Laguna pills are flat: no Material shadow under outlined or filled actions.
 it.stateListAnimator=null;it.elevation=0f;it.backgroundTintList=ColorStateList.valueOf(context.tone(if(primary)accent else R.color.bg))
 addView(it,LinearLayout.LayoutParams(-1,context.dp(48)).apply{topMargin=context.dp(8);bottomMargin=context.dp(4)});it.setOnClickListener{click()}
}
internal fun LinearLayout.card(title:String,accent:Int=R.color.accent):LinearLayout{
 val content=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;setPadding(context.dp(16),context.dp(14),context.dp(16),context.dp(14))}
 content.label(title,16f).apply{setTypeface(typeface,Typeface.BOLD);setTextColor(context.tone(R.color.text));setPadding(0,0,0,context.dp(12))}
 addView(MaterialCardView(context).apply{radius=context.dp(22).toFloat();setCardBackgroundColor(context.tone(R.color.card));cardElevation=0f;strokeWidth=0;strokeColor=context.tone(R.color.border);addView(content)},LinearLayout.LayoutParams(-1,-2).apply{topMargin=context.dp(12)})
 return content
}
internal fun Fragment.screen(title:String):Pair<ScrollView,LinearLayout>{
 val body=LinearLayout(requireContext()).apply{orientation=LinearLayout.VERTICAL;setPadding(context.dp(16),context.dp(12),context.dp(16),context.dp(24));label(title,28f)}
 return ScrollView(requireContext()).apply{isFillViewport=true;clipToPadding=false;addView(body)} to body
}
internal fun Fragment.confirm(title:String,action:()->Unit){BlurDialogBuilder(requireContext()).setTitle(title).setNegativeButton("Batal",null).setPositiveButton("Ya"){_,_->action()}.show()}
internal class MetricTile(context:Context,title:String,accent:Int=R.color.text):LinearLayout(context){
 val label=TextView(context).apply{text=title;textSize=12f;setTextColor(context.tone(R.color.muted))}
 val value=TextView(context).apply{text="—";fontFeatureSettings="tnum";textSize=20f;setTypeface(typeface,Typeface.BOLD);setTextColor(context.tone(accent));setPadding(0,context.dp(4),0,0);maxLines=2}
 init{orientation=VERTICAL;setPadding(context.dp(12),context.dp(10),context.dp(12),context.dp(12));minimumHeight=context.dp(64);rounded(context.tone(R.color.card_alt),14)
 addView(label);addView(value)}
}
internal fun LinearLayout.metricRows(vararg tiles:MetricTile,columns:Int=2){
 tiles.toList().chunked(columns).forEach{pair->addView(LinearLayout(context).apply{
  orientation=LinearLayout.HORIZONTAL
  pair.forEachIndexed{i,t->addView(t,LinearLayout.LayoutParams(0,-1,1f).apply{if(i<pair.lastIndex)marginEnd=context.dp(8)})}
  repeat(columns-pair.size){addView(Space(context),LinearLayout.LayoutParams(0,1,1f))}
 },LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=context.dp(8)})}
}
private val modelSeed=Regex("_s(\\d+)$",RegexOption.IGNORE_CASE)
internal fun modelSeedFor(id:String):String?=modelSeed.find(id)?.groupValues?.get(1)
private val lstmDimensions=Regex("lstm_(\\d+)x(\\d+)",RegexOption.IGNORE_CASE)
internal fun modelTitle(id:String, includeSeed:Boolean=true):String{
 val key=id.lowercase(Locale.ROOT)
 val dims=lstmDimensions.find(key)?.groupValues
 val architecture=when{
  "resnet" in key->"ResNet18-1D"
  "gru" in key->"GRU 2×208"
  "width035" in key||key.startsWith("d23_phone1124_mobile_")->"MobileNetV2-1D α0,35"
  "width050" in key||"width05_" in key->"MobileNetV2-1D α0,50"
  "mobilenet" in key->"MobileNetV2-1D"
  "lstm_concat" in key||key.startsWith("d23_final1130_lstm_")->"LSTM 2×256 (average + max pooling)"
  dims!=null->"LSTM ${dims[1]}×${dims[2]}"+when{
   "concat_pool" in key->" (average + max pooling)"
   "_gap" in key->" (Average Pooling)"
   else->""
  }
  "lstm" in key->"LSTM 2×64"
  else->return "Model lain"
 }
 return (if(includeSeed)modelSeedFor(id) else null)?.let{"$architecture · Seed $it"} ?: architecture
}
internal fun datasetTitle(id:String)=when(id){
 "d23_local1122_ptbxl","d23_ptbxl"->"PTB-XL internal · 778 rekaman"
 "d23_local1122_sph","d23_sph"->"SPH · kohort uji penuh · 14.575 rekaman"
 "d23_local1122_cpsc2018","d23_cpsc2018"->"CPSC2018 · kohort uji penuh · 2.808 rekaman"
 "d23_gru_cpsc2018_profile200","d23_cpsc2018_profile200","d23_phone1124_cpsc2018_profile200"->"CPSC2018 · subset 200 rekaman"
 "d23_sph_profile200","d23_gru_sph_profile200","d23_phone1124_sph_profile200"->"SPH · subset 200 rekaman"
 "d23_final1130_acceptance"->"Dataset Uji Singkat · 3 rekaman"
 "d23_acceptance_synthetic_window_cases"->"Data sintetis untuk uji fungsi"
 "d23_local1122_fixture"->"Dataset contoh"
 "d23_source_validation"->"Dataset Validasi PTB-XL"
 "record3_benchmark200"->"Subset · 200 rekaman"
 "record3_source_validation"->"Validation · 995 rekaman"
 "record3_external_target"->"Target · 2.812 rekaman"
 else->"Dataset lain"
}
internal fun resultMoment(j:JSONObject):String=runCatching{DateTimeFormatter.ofPattern("dd MMM · HH:mm",Locale.forLanguageTag("id-ID")).withZone(ZoneId.systemDefault()).format(Instant.parse(j.getString("started_at")))}.getOrDefault("Waktu tidak tersedia")
private val internalName=Regex("""(?i)demo|versi |v?0\.\d+|d23|e04|e35|uji fungsi|smoke|fixture|historis|kampanye|benchmark ponsel|paket arsip|[0-9a-f]{8}-[0-9a-f]{4}-|[0-9a-f]{64}""")
fun resultTitle(j:JSONObject):String{
 val name=j.optString("display_name").trim()
 if(name.isNotEmpty() && name!="null" && !internalName.containsMatchIn(name))return name
 val architecture=modelTitle(j.optString("model_id"),false).substringBefore(" (")
 return if(j.optString("mode")=="STREAM") "$architecture · ${resultMoment(j)}" else "$architecture · ${resultSource(j).substringBefore(" ·")}"
}
internal fun resultMode(j:JSONObject)=if(j.optString("mode")=="STREAM")"Stream" else "Batch"
internal fun resultSource(j:JSONObject)=if(j.optString("mode")=="STREAM")"Polar H10" else datasetTitle(j.optString("dataset_id"))
internal fun batchCompatibilityMessage(reason:String):String=when(reason){
 "Profil model/dataset tidak cocok"->"Profil inferensi model dan paket berbeda."
 "Kontrak window1000 tidak cocok"->"Bentuk masukan model dan format rekaman paket berbeda."
 "Kelas model/dataset tidak cocok"->"Daftar atau urutan kelas model dan paket berbeda."
 "Profil memerlukan FP32"->"Paket ini memerlukan model FP32."
 "Identitas source preprocessing berbeda"->"Prapemrosesan atau statistik normalisasi model dan paket berbeda."
 "Lead/normalisasi/frekuensi berbeda"->"Lead, normalisasi, atau frekuensi sampel model dan paket berbeda."
 else->reason
}
internal fun pct(value:Double?)=if(value!=null&&value.isFinite())"%.2f%%".format(Locale.forLanguageTag("id-ID"),value*100)else "—"
internal fun duration(ms:Long)="%02d:%02d".format(Locale.US,ms/60000,(ms/1000)%60)

// History keeps every ID. Identical signal bytes can have different preprocessing contracts.
internal fun DatasetItem.signalKey() = metadata.optString("sha256").takeIf { it.length == 64 } ?: id
internal fun evaluationDatasets(items: List<DatasetItem>, model: ModelItem?) =
    items.groupBy { it.signalKey() }.values.map { aliases ->
        aliases.firstOrNull { compatibility(model, it) == null } ?: aliases.first()
    }
