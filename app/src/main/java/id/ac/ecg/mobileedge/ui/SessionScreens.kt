package id.ac.ecg.mobileedge.ui

import android.os.Bundle
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.text.InputFilter
import android.text.TextUtils
import android.view.*
import android.widget.*
import androidx.activity.addCallback
import androidx.core.view.doOnAttach
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.*
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import id.ac.ecg.mobileedge.R
import id.ac.ecg.mobileedge.data.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

class ProcessFragment:Fragment(){
 private val vm:EvaluationViewModel by activityViewModels()
 private var render:Job?=null
 override fun onDestroyView(){render?.cancel();super.onDestroyView()}
 override fun onCreateView(inflater:LayoutInflater,container:ViewGroup?,savedInstanceState:Bundle?):View{
  val ctx=requireContext();val stream=vm.state.value.mode==ProcessingMode.STREAM;val accent=if(stream)R.color.stream else R.color.batch
  val frame=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(ctx.tone(R.color.bg))}
  val body=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}
  val scroll=ScrollView(ctx).apply{addView(body)}
  frame.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  val hero=LinearLayout(ctx).apply{
   orientation=LinearLayout.VERTICAL;setBackgroundColor(ctx.tone(R.color.hero))
   setPadding(ctx.dp(18),ctx.dp(12),ctx.dp(18),ctx.dp(30))
  }
  body.addView(hero)
  fun heroRow()=LinearLayout(ctx).apply{gravity=Gravity.CENTER_VERTICAL;hero.addView(this,LinearLayout.LayoutParams(-1,-2))}
  val top=heroRow()
  val title=top.label("",20f).apply{
   setTextColor(android.graphics.Color.WHITE);layoutParams=LinearLayout.LayoutParams(0,-2,1f)
  }
  val badge=top.label("",12f).apply{setTextColor(ctx.tone(R.color.trace));setTypeface(typeface,Typeface.BOLD)}
  hero.label(if(stream)"Slot selesai" else "Rekaman diproses",13f).apply{
   setTextColor(0xFFD3E9EB.toInt());setPadding(0,ctx.dp(14),0,0)
  }
  val tally=heroRow()
  val done=tally.label("",22f).apply{textSize=33f;setPadding(0,0,0,0);setTextColor(-1)}
  val total=tally.label("",19f).apply{setTextColor(0xFFB7DFDF.toInt());layoutParams=LinearLayout.LayoutParams(0,-2,1f);setPadding(0,ctx.dp(8),0,0)}
  val tag=tally.label("",12f).apply{
   setTypeface(typeface,Typeface.BOLD);rounded(0x20FFFFFF,18);setTextColor(-1)
   setPadding(ctx.dp(10),ctx.dp(5),ctx.dp(10),ctx.dp(5))
  }
  val wave=WavePanel(ctx).apply{accentColor=ctx.tone(R.color.trace);streamMode=stream;onSelect={vm.preview(it)}}
  hero.addView(wave)
  // Use the same WavePanel and preview callbacks as saved records. The two
  // class labels live in the summary, so the plot gets the full hero width.
  val controls=wave.getChildAt(0) as LinearLayout
  val waveInfo=controls.getChildAt(1) as TextView
  wave.getChildAt(1).visibility=View.GONE
  wave.getChildAt(2).layoutParams=LinearLayout.LayoutParams(-1,ctx.dp(128)).apply{topMargin=ctx.dp(6)}
  wave.bringChildToFront(controls)
  controls.removeView(waveInfo)
  controls.addView(waveInfo,0,LinearLayout.LayoutParams(0,-2,1f))
  waveInfo.gravity=Gravity.START
  controls.minimumHeight=ctx.dp(42);controls.gravity=Gravity.CENTER_VERTICAL
  for(i in 1..2){
   val arrow=controls.getChildAt(i) as Button
   arrow.stateListAnimator=null;arrow.elevation=0f;arrow.backgroundTintList=android.content.res.ColorStateList.valueOf(0)
   arrow.setTextColor(-1);arrow.setPadding(0,0,0,0)
  }
  val cards=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(ctx.dp(16),0,ctx.dp(16),ctx.dp(8))}
  body.addView(cards,LinearLayout.LayoutParams(-1,-2).apply{topMargin=-ctx.dp(34)})
  fun section(name:String,icon:Int):LinearLayout{
   val panel=cards.card(name)
   panel.setPadding(ctx.dp(16),ctx.dp(13),ctx.dp(16),ctx.dp(8))
   (panel.getChildAt(0) as TextView).apply{
    setCompoundDrawablesRelativeWithIntrinsicBounds(icon,0,0,0);compoundDrawablePadding=ctx.dp(8)
    setPadding(0,0,0,ctx.dp(4));gravity=Gravity.CENTER_VERTICAL
   }
   return panel
  }
  fun LinearLayout.pair(a:String,b:String,rule:Boolean=false):Pair<TextView,TextView>{
   val row=LinearLayout(ctx);addView(row,LinearLayout.LayoutParams(-1,-2))
   fun tile(name:String):TextView{
    val box=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}
    row.addView(box,LinearLayout.LayoutParams(0,-2,1f).apply{if(row.childCount==0)marginEnd=ctx.dp(14)})
    if(rule)box.addView(View(ctx).apply{setBackgroundColor(ctx.tone(R.color.border))},LinearLayout.LayoutParams(-1,1))
    box.label(name,13f).setPadding(0,ctx.dp(6),0,0)
    return box.label("—",19f).apply{setPadding(0,ctx.dp(1),0,ctx.dp(7));fontFeatureSettings="tnum"}
   }
   return tile(a) to tile(b)
  }
  val session=section(if(stream)"Ringkasan Stream" else "Ringkasan sesi",R.drawable.ic_file)
  val (primary,secondary)=session.pair(if(stream)"Prediksi terakhir" else "Aktual",if(stream)"Confidence" else "Prediksi")
  primary.setTextColor(ctx.tone(accent));if(!stream)secondary.setTextColor(ctx.tone(accent))
  val (score,macro)=session.pair(if(stream)"Slot terlewat" else "Accuracy",if(stream)"Jeda sinyal" else "Macro-F1",true)
  val counts=if(!stream)session.pair("Benar","Salah",true) else null
  val performance=section("Performa",R.drawable.ic_meter)
  val (cpuValue,ramValue)=performance.pair("CPU","PSS")
  if(stream)cards.label("ECG Polar H10 berbeda dari Lead I. Tanpa label acuan, Accuracy dan F1 tidak tersedia. Confidence bukan diagnosis.",12f).apply{
   rounded(ctx.tone(R.color.card_alt),12)
   setPadding(ctx.dp(10),ctx.dp(9),ctx.dp(10),ctx.dp(9))
   layoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=ctx.dp(10)}
  }
  val extra=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;visibility=View.GONE}
  val toggle=(performance.getChildAt(0) as TextView).apply{
   setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_meter,0,R.drawable.ic_down,0)
   contentDescription="Performa, grafik dan detail sesi"
  }
  cards.addView(extra)
  toggle.setOnClickListener{
   val open=extra.visibility==View.GONE
   extra.visibility=if(open)View.VISIBLE else View.GONE
   toggle.text=if(open)"Tutup grafik dan detail" else "Performa"
   if(open)scroll.post{scroll.smoothScrollTo(0,cards.top+performance.top+(performance.parent as View).top)}
  }
  val identity=extra.label("",13f)
  val progressText=extra.label("",13f)
  val progress=ProgressBar(ctx,null,android.R.attr.progressBarStyleHorizontal)
  extra.addView(progress,LinearLayout.LayoutParams(-1,ctx.dp(5)))
  val resourceCaption=extra.label("",13f)
  val charts=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL};extra.addView(charts)
  val cpu=MeasurementChartView(ctx).apply{lineColor=ctx.tone(accent)};charts.addView(cpu,LinearLayout.LayoutParams(0,ctx.dp(110),1f))
  val ram=MeasurementChartView(ctx).apply{lineColor=ctx.tone(accent)};charts.addView(ram,LinearLayout.LayoutParams(0,ctx.dp(110),1f))
  val detail=extra.label("Detail sesi",13f).apply{minHeight=ctx.dp(48);gravity=Gravity.CENTER;setTextColor(ctx.tone(R.color.text));isClickable=true;isFocusable=true}
  detail.setOnClickListener{
   val s=vm.state.value
   val text=buildString{appendLine(modelTitle(s.modelId.orEmpty()));appendLine(if(stream)"Polar H10" else datasetTitle(s.datasetId.orEmpty()));appendLine("${s.delegate.uppercase()} · ${s.threads} thread")
    if(stream){appendLine("Bersiap 20–30 s · aktif 300 s");appendLine("Jendela 10 s · interval 2 s");append("ECG dada; tanpa label aktual.")}else append("Prediksi berlaku untuk satu rekaman.")}
   BlurDialogBuilder(ctx).setTitle("Detail sesi").setMessage(text).setPositiveButton("Tutup",null).show()
  }
  val footer=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER;setPadding(ctx.dp(16),ctx.dp(6),ctx.dp(16),ctx.dp(10));setBackgroundColor(ctx.tone(R.color.bg))};frame.addView(footer)
  fun home(){findNavController().popBackStack(R.id.modeFragment,false)}
  val stop=footer.action("Hentikan"){confirm("Hentikan evaluasi?"){vm.stop()}}
  val save=footer.action("Simpan hasil",true,accent){
   vm.defaultResultName{default->if(isAdded&&vm.state.value.temporary!=null){
    val input=EditText(ctx).apply{hint=default;contentDescription="Nama hasil";inputType=android.text.InputType.TYPE_CLASS_TEXT;isSingleLine=false;maxLines=2;filters=arrayOf(InputFilter.LengthFilter(60));textSize=16f;setTextColor(ctx.tone(R.color.text));setHintTextColor(ctx.tone(R.color.muted));minHeight=ctx.dp(56);setPadding(ctx.dp(16),ctx.dp(12),ctx.dp(16),ctx.dp(12));rounded(ctx.tone(R.color.card_alt),16,ctx.tone(R.color.border))}
    val content=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(ctx.dp(24),ctx.dp(8),ctx.dp(24),ctx.dp(8));label("Nama hasil (opsional)",12f);addView(input,LinearLayout.LayoutParams(-1,-2))}
    val dialog=BlurDialogBuilder(ctx).setTitle("Simpan hasil").setView(content).setNegativeButton("Batal",null).setPositiveButton("Simpan",null).create()
    dialog.setOnShowListener{dialog.getButton(-1).setOnClickListener{val name=input.text.toString().trim();dialog.dismiss();vm.saveResult(name){home()}}};dialog.show()
   }}
  }
  val discard=footer.action("Buang hasil"){confirm("Buang hasil ini?"){vm.discardResult{home()}}}
  save.setIconResource(R.drawable.ic_download);stop.setIconResource(R.drawable.ic_stop)
  listOf(save,stop).forEach{it.iconGravity=com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_START;it.iconTint=android.content.res.ColorStateList.valueOf(it.currentTextColor)}
  footer.removeView(discard);footer.addView(discard,0)
  listOf(discard,save,stop).forEach{v->v.layoutParams=LinearLayout.LayoutParams(0,-2,if(v==discard)1f else 1.35f).apply{marginEnd=if(v==discard)ctx.dp(8) else 0}}
  frame.doOnAttach{
   requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner){if(vm.controller.active)confirm("Hentikan evaluasi?"){vm.stop()}else if(vm.controller.unresolved)confirm("Buang hasil ini?"){vm.discardResult{home()}}else findNavController().popBackStack()}
   render=viewLifecycleOwner.lifecycleScope.launch{viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED){vm.state.collect{s->
    if(stream && s.phase==SessionPhase.PREPARING){frame.post{
     if(isAdded && vm.state.value.phase==SessionPhase.PREPARING && vm.controller.stopReason==null && !parentFragmentManager.isStateSaved && parentFragmentManager.findFragmentByTag("stream_standby")==null)StreamStandbyDialog().show(parentFragmentManager,"stream_standby")
    }}
    val model=modelTitle(s.modelId.orEmpty(),false).substringBefore("-1D").substringBefore(" ")
    title.text=if(stream)"Stream · $model" else "Batch · $model"
    badge.text="● "+when(s.phase){
     SessionPhase.PREPARING->if(stream&&s.streamSnapshot!=null)s.streamSnapshot.phase else "Persiapan"
     SessionPhase.RUNNING->"Berjalan"
     SessionPhase.COMPLETED->"Selesai"
     SessionPhase.INTERRUPTED->"Dihentikan"
     SessionPhase.FAILED->"Gagal"
     else->"Evaluasi"
    }
    wave.show(s.wave,s.busy,s.waveMessage)
    s.wave?.let{record->
     waveInfo.text=if(stream)"Polar H10 · ${vm.streamCondition}     ${record.id}" else
      "ID ${record.id.substringAfterLast('/')} · Lead I   (${record.index+1}/${record.count})"
    }
    done.text=s.done.toString()
    total.text=if(stream)" / 150" else " / ${s.total}"
    tag.text=if(stream)duration(s.elapsedMs) else datasetTitle(s.datasetId.orEmpty()).substringBefore(" ·").substringBefore(" internal")
    primary.text=if(stream)s.wave?.predicted?:"—" else s.wave?.actual?:"—"
    secondary.text=if(stream)pct(s.confidence) else s.wave?.predicted?:"—"
    progress.isIndeterminate=vm.controller.phase==SessionPhase.PREPARING
    identity.text="${modelTitle(s.modelId.orEmpty())}\n${s.delegate.uppercase()} · ${s.threads} thread"
    if(stream){
     val snap=s.streamSnapshot
     score.text=snap?.skipped?.toString()?:"—";macro.text=snap?.gaps?.toString()?:"—"
     progressText.text="${s.sensorStatus} · ${vm.streamCondition}\n${snap?.samples?:"—"} sampel · Baterai ${s.sensorBattery?.let{"$it%"}?:"—"} · HR ${vm.polar.heartRate?:"—"} bpm\n${s.elapsedMs/1000}/300 s aktif"
     progress.max=300;progress.progress=(s.elapsedMs/1000).toInt().coerceAtMost(300)
    }else{
     score.text=pct(if(s.observedProcessed==0)null else s.correct.toDouble()/s.observedProcessed)
     macro.text=pct(s.macroF1)
     counts?.first?.text=s.correct.toString();counts?.second?.text=(s.observedProcessed-s.correct).toString()
     progressText.text="${datasetTitle(s.datasetId.orEmpty())}\nDurasi ${duration(s.elapsedMs)} · Confidence ${pct(s.confidence)}"
     progress.max=s.total.coerceAtLeast(1);progress.progress=s.done
    }
    (cpuValue.parent as LinearLayout).let{(it.getChildAt(0) as TextView).text=if(s.busy)"CPU" else "CPU rata-rata"}
    (ramValue.parent as LinearLayout).let{(it.getChildAt(0) as TextView).text=if(s.busy)"PSS" else "PSS rata-rata"}
    val p=s.temporary?.json?.optJSONObject("performance")
    val cv=if(s.busy)s.samples.lastOrNull()?.cpuCapacityPercent else p?.optDouble("mean_cpu_capacity_percent",Double.NaN)
    val rv=if(s.busy)s.samples.lastOrNull()?.pssMib else p?.optDouble("mean_ram_mb",Double.NaN)
    fun number(v:Double?,unit:String)=if(v!=null&&v.isFinite())"%.2f %s".format(Locale.forLanguageTag("id-ID"),v,unit)else "—"
    cpuValue.text=number(cv,"%");ramValue.text=number(rv,"MiB");resourceCaption.text=if(s.busy)"Langsung" else "Rata-rata sesi"
    cpu.show("CPU","%",s.samples.mapNotNull{it.cpuCapacityPercent?.let{v->it.elapsedMs to v}},100.0);ram.show("RAM PSS","MiB",s.samples.map{it.elapsedMs to it.pssMib})
    stop.visibility=if(vm.controller.active)View.VISIBLE else View.GONE;save.visibility=if(!vm.controller.active&&s.temporary!=null)View.VISIBLE else View.GONE;discard.visibility=if(!vm.controller.active)View.VISIBLE else View.GONE
    save.isEnabled=!s.busy;discard.isEnabled=!s.busy
    s.error?.let{vm.clearError();BlurDialogBuilder(ctx).setTitle("Sesi berhenti").setMessage(it).setPositiveButton("Tutup",null).show()}
   }}}
  }
  return frame
 }
}

class HistoryFragment:Fragment(){
 private val vm:EvaluationViewModel by activityViewModels()
 private var rowsJob:Job?=null
 override fun onDestroyView(){rowsJob?.cancel();super.onDestroyView()}
 override fun onCreateView(inflater:LayoutInflater,container:ViewGroup?,savedInstanceState:Bundle?):View{
  vm.releaseSavedDetail()
  val ctx=requireContext();val frame=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(ctx.dp(16),ctx.dp(12),ctx.dp(16),0)}
  frame.label("Hasil",22f)
  frame.action("Bandingkan hasil",true){findNavController().navigate(R.id.comparisonFragment)}
  val status=frame.label("Memuat riwayat…",14f)
  val adapter=RunSummaryAdapter(open={run->vm.openSaved(run.id);findNavController().navigate(R.id.resultsFragment)})
  val filters=RadioGroup(ctx).apply{orientation=LinearLayout.HORIZONTAL}
  frame.addView(filters)
  val byMode=listOf("Semua","Batch","Stream").map{caption->
   RadioButton(ctx).apply{
    id=View.generateViewId();text=caption;textSize=13f;gravity=Gravity.CENTER;minHeight=ctx.dp(48)
    buttonDrawable=null;filters.addView(this,RadioGroup.LayoutParams(0,-2,1f))
   }
  }
  fun filterResults(all:List<RunSummary>,index:Int){
   val subset=all.filter{index==0 || it.mode.equals(byMode[index].text.toString(),true)}
   byMode.forEachIndexed{i,v->
    v.rounded(ctx.tone(if(index==i)R.color.tint else R.color.bg),24)
    v.setTextColor(ctx.tone(if(index==i)R.color.accent else R.color.muted))
   }
   status.text="${subset.size} hasil";adapter.submitList(subset)
  }
  frame.addView(androidx.recyclerview.widget.RecyclerView(ctx).apply{
   layoutManager=androidx.recyclerview.widget.LinearLayoutManager(ctx);this.adapter=adapter
   clipToPadding=false;setPadding(0,ctx.dp(8),0,ctx.dp(16))
  },LinearLayout.LayoutParams(-1,0,1f))
  rowsJob=vm.savedRuns({runs->filters.setOnCheckedChangeListener{_,id->filterResults(runs,byMode.indexOfFirst{it.id==id}.coerceAtLeast(0))};filters.check(byMode.first().id)},
   {message->status.text="Riwayat tidak dapat dibaca: $message"})
  return frame
 }
}

class ComparisonFragment:Fragment(){
 private val vm:EvaluationViewModel by activityViewModels()
 private val selectedIds=linkedSetOf<String>();private var showing=false
 private var modelFilter:String?=null
 private var modeFilter:String?=null
 private var query=""
 private var rowsJob:Job?=null;private var comparisonJob:Job?=null;private var secondPair:Job?=null
 override fun onDestroyView(){rowsJob?.cancel();comparisonJob?.cancel();secondPair?.cancel();super.onDestroyView()}
 override fun onSaveInstanceState(outState:Bundle){
  outState.putStringArrayList("selected",ArrayList(selectedIds))
  outState.putBoolean("showing",showing)
  outState.putString("modelFilter",modelFilter)
  outState.putString("modeFilter",modeFilter)
  outState.putString("query",query)
  super.onSaveInstanceState(outState)
 }
 override fun onCreateView(inflater:LayoutInflater,container:ViewGroup?,savedInstanceState:Bundle?):View{
  vm.releaseSavedDetail()
  savedInstanceState?.let{state->
   selectedIds.clear();selectedIds.addAll(state.getStringArrayList("selected").orEmpty())
   showing=state.getBoolean("showing")
   modelFilter=state.getString("modelFilter")
   modeFilter=state.getString("modeFilter")
   query=state.getString("query").orEmpty()
  }
  val ctx=requireContext();val frame=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(ctx.dp(16),ctx.dp(12),ctx.dp(16),0)}
  val top=LinearLayout(ctx).apply{gravity=Gravity.CENTER_VERTICAL}
  frame.addView(top,LinearLayout.LayoutParams(-1,ctx.dp(48)))
  val back=ImageButton(ctx).apply{setImageResource(R.drawable.ic_back);setBackgroundColor(0);contentDescription="Kembali"}
  top.addView(back,LinearLayout.LayoutParams(ctx.dp(42),-1))
  val heading=top.label("Bandingkan hasil",20f).apply{layoutParams=LinearLayout.LayoutParams(0,-2,1f)}
  val modeTag=top.label("",12f).apply{
   visibility=View.GONE;rounded(ctx.tone(R.color.tint),10);setTextColor(ctx.tone(R.color.accent))
   setPadding(ctx.dp(10),ctx.dp(5),ctx.dp(10),ctx.dp(5))
  }
  val hint=frame.label("Pilih 2–4 hasil dengan mode dan sumber yang sama. Bandingkan model berbeda pada satu seed atau satu model pada seed berbeda.",13f)
  val reason=frame.label("Memuat riwayat…",14f)
  val search=EditText(ctx).apply{
   this.hint="Cari model, dataset, mode, atau seed";textSize=14f
   setSingleLine();minHeight=ctx.dp(48);setTextColor(ctx.tone(R.color.text));setHintTextColor(ctx.tone(R.color.muted))
   setPadding(ctx.dp(16),0,ctx.dp(16),0);rounded(ctx.tone(R.color.card),15)
   setText(query)
  }
  frame.addView(search)
  val filters=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL}
  frame.addView(filters,LinearLayout.LayoutParams(-1,-2).apply{topMargin=ctx.dp(12)})
  fun filterButton(title:String,weight:Float,gapAfter:Int)=filters.action(title){}.apply{
   layoutParams=LinearLayout.LayoutParams(0,ctx.dp(48),weight).apply{marginEnd=ctx.dp(gapAfter)}
   setInsetTop(0);setInsetBottom(0)
   cornerRadius=ctx.dp(14)
   setPaddingRelative(ctx.dp(12),ctx.dp(3),ctx.dp(12),ctx.dp(3))
   gravity=Gravity.START or Gravity.CENTER_VERTICAL
   textSize=13f;maxLines=2;ellipsize=TextUtils.TruncateAt.END
   setIconResource(R.drawable.ic_filter_dropdown)
   iconGravity=MaterialButton.ICON_GRAVITY_END
   iconSize=ctx.dp(16);iconPadding=ctx.dp(6)
   isEnabled=false
  }
  val filterModel=filterButton("Semua model",1.6f,10)
  val filterMode=filterButton("Semua mode",1f,0)
  fun showFilter(button:MaterialButton,label:String,selected:String?,fallback:String){
   button.text=selected ?: fallback
   button.contentDescription="Filter $label, ${button.text}"
   val foreground=ctx.tone(if(selected!=null)R.color.accent else R.color.text)
   button.setTextColor(foreground)
   button.iconTint=ColorStateList.valueOf(foreground)
   button.backgroundTintList=ColorStateList.valueOf(ctx.tone(if(selected!=null)R.color.tint else R.color.card))
   button.strokeColor=ColorStateList.valueOf(ctx.tone(if(selected!=null)R.color.accent else R.color.border))
  }
  val empty=frame.label("Tidak ada hasil yang cocok.",13f).apply{visibility=View.GONE}
  val list=androidx.recyclerview.widget.RecyclerView(ctx).apply{layoutManager=androidx.recyclerview.widget.LinearLayoutManager(ctx);clipToPadding=false;setPadding(0,ctx.dp(12),0,ctx.dp(8))}
  frame.addView(list,LinearLayout.LayoutParams(-1,0,1f))
  val result=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}
  val scroll=ScrollView(ctx).apply{addView(result);visibility=View.GONE};frame.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  val footer=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(0,ctx.dp(6),0,ctx.dp(10))};frame.addView(footer)
  val compare=footer.action("Bandingkan",true){};compare.isEnabled=false
  var loading=false
  var visibleIds=emptySet<String>()
  var historyLoaded=false
  fun updateSelection(){
   val hidden=selectedIds.count{it !in visibleIds}
   reason.setTextColor(ctx.tone(R.color.muted))
   reason.text="${selectedIds.size}/4 dipilih"+if(hidden>0)" · $hidden di luar filter" else ""
   compare.isEnabled=!loading && selectedIds.size in 2..4
  }
  back.setOnClickListener{
   if(showing){
    showing=false;hint.visibility=View.VISIBLE;search.visibility=View.VISIBLE;filters.visibility=View.VISIBLE;scroll.visibility=View.GONE
    result.removeAllViews();list.visibility=View.VISIBLE;reason.visibility=View.VISIBLE
    if(historyLoaded && visibleIds.isEmpty())empty.visibility=View.VISIBLE
    compare.visibility=View.VISIBLE;updateSelection()
    heading.text="Bandingkan hasil";modeTag.visibility=View.GONE;back.contentDescription="Kembali"
   }else findNavController().popBackStack()
  }
  frame.doOnAttach{
   requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner){back.performClick()}
  }
  fun renderComparison(){
   if(loading || selectedIds.size !in 2..4)return
   search.clearFocus();androidx.core.view.ViewCompat.getWindowInsetsController(search)?.hide(androidx.core.view.WindowInsetsCompat.Type.ime())
   loading=true;compare.isEnabled=false;reason.text="Memuat perbandingan…"
   val ids=selectedIds.toList()
   val failure:(String)->Unit={message->
    loading=false;showing=false;compare.isEnabled=selectedIds.size in 2..4
    reason.setTextColor(ctx.tone(R.color.error));reason.text=when(message){
     "Versi protokol pengukuran berbeda."->"Protokol waktu berbeda. Pilih hasil dari protokol yang sama atau jalankan ulang model di mode Batch dengan pengaturan yang sama."
     "Hash dataset berbeda."->"Dataset target berbeda. Pilih hasil dari dataset yang sama (PTB-XL, SPH, atau CPSC2018)."
     "Konfigurasi thread/backend berbeda."->"Backend atau jumlah thread CPU berbeda. Pilih hasil dengan konfigurasi yang sama."
     else->message
    }
   }
   fun present(chosen:List<RunItem>){
    loading=false
    val error=runCatching { ComparisonDialog.rejection(chosen) }.getOrElse{"Identitas hasil tidak lengkap."}
    if(error!=null){failure(error);return}
    showing=true;hint.visibility=View.GONE;search.visibility=View.GONE;filters.visibility=View.GONE
    empty.visibility=View.GONE;list.visibility=View.GONE;reason.visibility=View.GONE;compare.visibility=View.GONE
    result.removeAllViews();result.addView(ComparisonDialog.table(ctx,chosen));scroll.visibility=View.VISIBLE
    heading.text="Perbandingan";modeTag.text=resultMode(chosen.first().json);modeTag.visibility=View.VISIBLE;back.contentDescription="Pilih hasil lain";scroll.post{scroll.scrollTo(0,0)}
   }
   comparisonJob=if(ids.size==4){
    vm.comparison(ids.take(2),{first->
     secondPair=vm.comparison(ids.drop(2),{second->present(first+second)},failure)
    },failure)
   }else vm.comparison(ids,::present,failure)
  }
  val adapter=RunSummaryAdapter(selected=selectedIds,select={id,checked->
   when{
    loading->false
    checked&&selectedIds.size>=4->{reason.text="Maksimal 4 hasil";false}
    else->{if(checked)selectedIds.add(id)else selectedIds.remove(id);updateSelection();true}
   }
  });list.adapter=adapter
  compare.setOnClickListener{renderComparison()}
  rowsJob=vm.savedRuns({runs->
   historyLoaded=true
   selectedIds.retainAll(runs.map{it.id}.toSet())
   val modelNames=runs.associate{it.id to modelTitle(it.modelId,false)}
   val modelOptions=modelNames.values.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)
   if(modelFilter !in modelOptions)modelFilter=null
   val indexed=runs.associate{row->
    val j=row.json()
    row.id to listOf(resultTitle(j),modelTitle(row.modelId),resultSource(j),resultMode(j)).joinToString(" ")
   }
   fun applyFilters(scrollToTop:Boolean=false){
    val words=query.split(Regex("\\s+")).filter{it.isNotEmpty()}
    val filtered=runs.filter{row->
     (modelFilter==null || modelNames.getValue(row.id)==modelFilter) &&
         (modeFilter==null || row.mode.equals(modeFilter,true)) &&
         words.all{indexed.getValue(row.id).contains(it,true)}
    }
    visibleIds=filtered.map{it.id}.toSet()
    adapter.submitList(filtered){if(scrollToTop && filtered.isNotEmpty())list.scrollToPosition(0)}
    empty.text=if(runs.isEmpty())"Belum ada hasil tersimpan." else "Tidak ada hasil yang cocok."
    empty.visibility=if(filtered.isEmpty() && !showing)View.VISIBLE else View.GONE
    showFilter(filterModel,"model",modelFilter,"Semua model")
    showFilter(filterMode,"mode",modeFilter,"Semua mode")
    if(!loading)updateSelection()
   }
   fun chooseFilter(title:String,options:List<String>,selected:String?,choose:(String?)->Unit){
    BlurDialogBuilder(ctx).setTitle(title)
     .setSingleChoiceItems(options.toTypedArray(),options.indexOf(selected).coerceAtLeast(0)){dialog,index->
      choose(options[index].takeIf{index>0});dialog.dismiss();applyFilters(scrollToTop=true)
     }
     .setNegativeButton("Batal",null).show()
   }
   filterModel.isEnabled=runs.isNotEmpty()
   filterMode.isEnabled=runs.isNotEmpty()
   filterModel.setOnClickListener{chooseFilter("Filter model",listOf("Semua model")+modelOptions,modelFilter){modelFilter=it}}
   filterMode.setOnClickListener{chooseFilter("Filter mode",listOf("Semua mode","Batch","Stream"),modeFilter){modeFilter=it}}
   search.doAfterTextChanged{text->query=text.toString();applyFilters(scrollToTop=true)}
   applyFilters()
   if(showing)renderComparison()
  },{message->reason.text="Riwayat tidak dapat dibaca: $message"})
  return frame
 }
}

