package id.ac.ecg.mobileedge.ui

import android.Manifest
import android.content.res.ColorStateList
import android.os.*
import android.view.*
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.*
import androidx.navigation.fragment.findNavController
import com.google.android.material.chip.Chip
import id.ac.ecg.mobileedge.R
import id.ac.ecg.mobileedge.databinding.FragmentEvaluateBinding
import id.ac.ecg.mobileedge.stream.StreamProfile
import kotlinx.coroutines.launch
import java.util.Locale

class EvaluateFragment:PreparationFragment(false)

/** Batch and Stream deliberately share the same layout and configuration controls. */
open class PreparationFragment(private val stream:Boolean):Fragment(){
 protected val vm:EvaluationViewModel by activityViewModels()
 private var binding:FragmentEvaluateBinding?=null
 private var models=emptyList<String>();private var datasets=emptyList<String>();private var threadChoices=emptyList<Int>()
 // NNAPI stays a visible choice, but the session itself always runs on CPU.
 private var nnapiPicked=false
 private val chipThreads=mutableMapOf<Int,Int>()
 private val accent get()=if(stream)R.color.stream else R.color.batch
 private val permission=registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){result->
  if(result.values.all{it})showPairingPanel()else BlurDialogBuilder(requireContext()).setTitle("Izin Bluetooth diperlukan").setMessage("Izinkan Bluetooth melalui pengaturan aplikasi, lalu coba lagi.").setPositiveButton("Tutup",null).show()
 }
 private fun showPairingPanel(){showPolarPairing(this,vm){binding?.streamCondition?.setText(vm.streamCondition)}}
 private fun pairing(){
  val permissions=if(Build.VERSION.SDK_INT>=31)arrayOf(Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT)else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
  if(permissions.all{ContextCompat.checkSelfPermission(requireContext(),it)==android.content.pm.PackageManager.PERMISSION_GRANTED})showPairingPanel()else permission.launch(permissions)
 }
 override fun onCreateView(inflater:LayoutInflater,container:ViewGroup?,savedInstanceState:Bundle?)=FragmentEvaluateBinding.inflate(inflater,container,false).also{binding=it}.root
 override fun onViewCreated(view:View,savedInstanceState:Bundle?){
  val b=binding!!;view.enterGently();if(!vm.controller.unresolved)vm.chooseMode(if(stream)ProcessingMode.STREAM else ProcessingMode.BATCH)
  b.back.setOnClickListener{findNavController().popBackStack()}
  // Two steps: architecture, then seed with package details. Still selects one ModelItem.
  b.modelBlock.setOnClickListener{if(b.modelSelect.isEnabled)showModelPicker()}
  b.modelSelect.setOnTouchListener{_,e->if(e.action==MotionEvent.ACTION_UP)b.modelBlock.performClick();true}
  b.datasetBlock.setOnClickListener{b.datasetSelect.performClick()}
  fun choices(names:List<String>)=object:ArrayAdapter<String>(requireContext(),R.layout.item_spinner,names){
   override fun getView(position:Int,convertView:View?,parent:android.view.ViewGroup):View{
    val row=super.getView(position,convertView,parent) as TextView
    row.text=getItem(position)?.substringBefore(" · ")?.substringBefore(" (")
    return row
   }
  }
  b.pageTitle.text=if(stream)"Mode Stream" else "Mode Batch";b.pageSubtitle.text=if(stream)"Evaluasi aliran ECG dari Polar H10" else "Evaluasi rekaman berlabel"
  b.datasetBlock.visibility=if(stream)View.GONE else View.VISIBLE;b.streamBlock.visibility=if(stream)View.VISIBLE else View.GONE
  b.start.backgroundTintList=ColorStateList.valueOf(requireContext().tone(accent));b.start.setTextColor(requireContext().tone(R.color.on_accent))
  fun tint(v:View){if(v is TextView&&v.text.toString() in listOf("Perangkat","Model dan sumber","Konfigurasi"))v.setTextColor(requireContext().tone(R.color.text));if(v is android.view.ViewGroup)for(i in 0 until v.childCount)tint(v.getChildAt(i))};tint(view)
  val startTint=b.start.backgroundTintList
  fun updateStart(){val s=vm.state.value;val reason=if(stream)StreamProfile.rejection(s.model)else s.incompatible ?: s.configurationRejection
   b.start.isEnabled=reason==null&&!s.busy&&!vm.controller.unresolved&&s.hardware!=null&&(!stream||(s.sensorReady&&b.streamCondition.text.toString().isNotBlank()))
   // With NNAPI picked the button looks unavailable but still answers a tap with the reason.
   b.start.backgroundTintList=if(nnapiPicked)ColorStateList.valueOf(requireContext().tone(R.color.muted)) else startTint
   b.start.alpha=if(b.start.isEnabled&&!nnapiPicked)1f else .55f
  }
  fun applyBackend(){
   val s=vm.state.value
   val want=if(nnapiPicked)R.id.nnapi else R.id.cpu;if(b.delegateGroup.checkedChipId!=want)b.delegateGroup.check(want)
   b.cpuThreadSettings.visibility=if(nnapiPicked)View.GONE else View.VISIBLE
   b.backendNote.text=when{nnapiPicked->"Akselerator NNAPI tidak tersedia untuk evaluasi ini. Pilih CPU untuk memulai.";s.researchBatch->"Model ini hanya mendukung CPU.";else->""}
   b.backendNote.setTextColor(requireContext().tone(if(nnapiPicked)R.color.error else R.color.muted))
   b.backendNote.visibility=if(b.backendNote.text.isBlank())View.GONE else View.VISIBLE
   updateStart()
  }
  (b.streamCondition.parent as View).visibility=View.GONE;b.streamProtocol.visibility=View.GONE
  b.streamCondition.setText(vm.streamCondition);b.streamCondition.doAfterTextChanged{vm.streamCondition=it.toString();updateStart()}
  b.pairPolar.setOnClickListener{pairing()}
  b.streamProtocol.setOnClickListener{BlurDialogBuilder(requireContext()).setTitle("Protokol Stream").setMessage("Bersiap 20–30 s · pengamatan 300 s\nJendela 10 s · interval 2 s\nECG 130 → 100 Hz\n\nECG dada Polar berbeda dari Lead I pelatihan. Tanpa label aktual, sesi tidak menghitung akurasi.").setPositiveButton("Tutup",null).show()}
  fun listener(model:Boolean)=object:AdapterView.OnItemSelectedListener{
   override fun onItemSelected(parent:AdapterView<*>?,v:View?,position:Int,id:Long){if(parent?.selectedItemPosition!=position)return;if(model)vm.chooseModel(models.getOrNull(position))else vm.chooseDataset(datasets.getOrNull(position))}
   override fun onNothingSelected(parent:AdapterView<*>?){}
  }
  b.modelSelect.onItemSelectedListener=listener(true);b.datasetSelect.onItemSelectedListener=listener(false)
  b.threadGroup.setOnCheckedStateChangeListener{_,ids->ids.firstOrNull()?.let{chipThreads[it]}?.let{if(it!=vm.state.value.threads)vm.configure(threads=it)}}
  b.delegateGroup.setOnCheckedStateChangeListener{_,ids->if(ids.isNotEmpty()){nnapiPicked=ids[0]==R.id.nnapi;if(vm.state.value.delegate!="cpu")vm.configure(delegate="cpu");applyBackend()}}
  fun tintChip(chip:Chip){
   val ctx=requireContext();val states=arrayOf(intArrayOf(android.R.attr.state_checked),intArrayOf())
   val color=ctx.tone(accent);val background=ctx.tone(R.color.card)
   chip.chipBackgroundColor=ColorStateList(states,intArrayOf(background,ctx.tone(R.color.card_alt)))
   chip.setTextColor(ColorStateList(states,intArrayOf(color,ctx.tone(R.color.muted))))
   chip.chipStrokeColor=ColorStateList.valueOf(color);chip.chipStrokeWidth=0f
   chip.isCheckedIconVisible=false;chip.isChipIconVisible=false;chip.isCloseIconVisible=false
   chip.chipStartPadding=ctx.dp(12).toFloat();chip.chipEndPadding=ctx.dp(12).toFloat()
   chip.textStartPadding=0f;chip.textEndPadding=0f;chip.textAlignment=View.TEXT_ALIGNMENT_CENTER;chip.textSize=13f;chip.setTypeface(chip.typeface,android.graphics.Typeface.BOLD)
   val backend=chip.id==R.id.cpu||chip.id==R.id.nnapi
   val width=maxOf(ctx.dp(if(backend)80 else 48),kotlin.math.ceil(chip.paint.measureText(if(backend)"NNAPI" else "8")).toInt()+ctx.dp(24))
   chip.layoutParams=com.google.android.material.chip.ChipGroup.LayoutParams(width,ctx.dp(48))
   chip.chipMinHeight=ctx.dp(40).toFloat();chip.ensureAccessibleTouchTarget(ctx.dp(48))
  }
  tintChip(b.cpu);tintChip(b.nnapi)
  fun alignChips(group:com.google.android.material.chip.ChipGroup){
   if(group.width<=0||group.childCount==0)return
   val width=(group.width-group.paddingLeft-group.paddingRight)/group.childCount
   for(i in 0 until group.childCount){
    val chip=group.getChildAt(i) as Chip
    val target=maxOf(width,chip.paint.measureText(chip.text.toString()).toInt()+requireContext().dp(26))
    if(chip.layoutParams.width!=target)chip.layoutParams=chip.layoutParams.apply{this.width=target}
   }
  }
  for(group in listOf(b.delegateGroup,b.threadGroup))group.addOnLayoutChangeListener{_,_,_,_,_,_,_,_,_->alignChips(group)}
  b.start.setOnClickListener{if(nnapiPicked){
    BlurDialogBuilder(requireContext()).setTitle("NNAPI tidak dapat digunakan")
     .setMessage("Akselerator NNAPI tidak tersedia untuk evaluasi ini. Beralih ke CPU untuk memulai evaluasi.")
     .setPositiveButton("Beralih ke CPU"){_,_->nnapiPicked=false;applyBackend()}.setNegativeButton("Tutup",null).show()
    return@setOnClickListener}
   if(stream)vm.startStream(b.streamCondition.text.toString().trim())else vm.start();if(vm.controller.unresolved)findNavController().navigate(R.id.processFragment)}
  b.hardwareDetails.setOnClickListener{vm.state.value.hardware?.let{h->BlurDialogBuilder(requireContext()).setTitle("Detail perangkat").setMessage(hardwareFacts(h)).setPositiveButton("Tutup",null).show()}}
  viewLifecycleOwner.lifecycleScope.launch{viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED){vm.state.collect{s->
   val nm=s.models.map{it.id};val options=evaluationDatasets(s.datasets,s.model);val nd=options.map{it.id}
   if(models!=nm||b.modelSelect.adapter==null){models=nm;b.modelSelect.adapter=choices(models.map{modelTitle(it)})}
   if(datasets!=nd||b.datasetSelect.adapter==null){datasets=nd;b.datasetSelect.adapter=choices(datasets.map(::datasetTitle))}
   val mi=models.indexOf(s.modelId);if(mi>=0&&b.modelSelect.selectedItemPosition!=mi)b.modelSelect.setSelection(mi)
   // Resolve a hidden historical ID to its visible row even when the row number stays the same.
   val di=options.indexOfFirst{it.signalKey()==s.dataset?.signalKey()}
   if(!stream && di>=0 && !s.busy && !vm.controller.unresolved && nd[di]!=s.datasetId){
    b.datasetSelect.setSelection(di)
    vm.chooseDataset(nd[di])
    return@collect
   }
   if(di>=0&&b.datasetSelect.selectedItemPosition!=di)b.datasetSelect.setSelection(di)
   s.hardware?.let{h->
    b.deviceTitle.text=if(h.model.contains("SM-A245"))"Galaxy A24" else h.model;b.deviceSummary.text="${h.threadLimit} inti · %.2f GiB RAM".format(Locale.forLanguageTag("id-ID"),h.ramBytes/1073741824.0)
    if(threadChoices!=s.threadChoices){threadChoices=s.threadChoices;b.threadGroup.removeAllViews();chipThreads.clear()
     for(n in threadChoices){val chip=Chip(requireContext(),null,com.google.android.material.R.attr.chipStyle).apply{id=when(n){1->R.id.thread1;2->R.id.thread2;4->R.id.thread4;else->View.generateViewId()};text=n.toString();isCheckable=true;contentDescription="Jumlah thread CPU: $n"};tintChip(chip);chipThreads[chip.id]=n;b.threadGroup.addView(chip)}
    }
   }
   b.hardwareDetails.isEnabled=s.hardware!=null
   chipThreads.entries.firstOrNull{it.value==s.threads}?.let{if(b.threadGroup.checkedChipId!=it.key)b.threadGroup.check(it.key)}
   if(s.delegate=="nnapi"&&!s.busy&&!vm.controller.unresolved){nnapiPicked=true;vm.configure(delegate="cpu")}
   b.modelDetails.text=s.model?.let{val dtype=it.metadata.getString("quantization");"Seed ${modelSeedFor(it.id)?:"—"} · ${if(dtype=="float32")"FP32" else dtype} · ${it.classes.size} kelas"}?:"Pilih model"
   b.datasetDetails.text=s.dataset?.let{"${it.count} rekaman · "+it.classes.joinToString(" · ")}?:"Pilih dataset"
   // A scan can keep running after connection; its text must not hide the ready state.
   b.sensorState.text=if(s.sensorReady&&s.sensorStatus.startsWith("Mencari"))"Polar H10 siap" else s.sensorStatus;b.pairPolar.text=if(s.sensorReady)"Polar H10 · Terhubung" else "Pairing Polar H10"
   val reason=if(stream)StreamProfile.rejection(s.model)else s.incompatible ?: s.configurationRejection
   b.compatibility.text=if(!stream&&s.incompatible!=null)"${batchCompatibilityMessage(s.incompatible!!)}\nPilih model atau paket lain." else reason?:if(stream)"" else "Siap dievaluasi";b.compatibility.visibility=if(stream&&reason==null)View.GONE else View.VISIBLE
   b.compatibility.setCompoundDrawablesRelativeWithIntrinsicBounds(if(reason==null)R.drawable.ic_good else 0,0,0,0)
   b.compatibility.setTextColor(requireContext().tone(if(reason==null)accent else R.color.error))
   val enabled=!s.busy&&!vm.controller.unresolved
   listOf(b.modelSelect,b.datasetSelect,b.pairPolar,b.streamCondition).forEach{it.isEnabled=enabled}
   for(g in listOf(b.threadGroup,b.delegateGroup))for(i in 0 until g.childCount)g.getChildAt(i).isEnabled=enabled
   b.nnapi.alpha=if(b.nnapi.isEnabled)1f else .45f;applyBackend()
   s.error?.let{vm.clearError();BlurDialogBuilder(requireContext()).setTitle("Persiapan evaluasi").setMessage(it).setPositiveButton("Tutup",null).show()}
  }}}
 }
 private fun showModelPicker(){
  val ctx=requireContext();val s=vm.state.value
  if(s.busy||vm.controller.unresolved||s.models.isEmpty())return
  val locale=Locale.forLanguageTag("id-ID")
  val order=listOf("ResNet18-1D","MobileNetV2-1D","LSTM","GRU")
  val families=s.models.groupBy{modelTitle(it.id,false).substringBefore(" (")}
   .toList().sortedBy{(name,_)->order.indexOfFirst{name.startsWith(it)}.let{if(it<0)order.size else it}}
  fun styled(text:String):CharSequence=android.text.SpannableString(text).apply{val end=text.indexOf('\n').let{if(it<0)text.length else it}
   setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD),0,end,0);setSpan(android.text.style.ForegroundColorSpan(ctx.tone(R.color.text)),0,end,0)
   if(end<text.length){setSpan(android.text.style.RelativeSizeSpan(.86f),end,text.length,0);setSpan(android.text.style.ForegroundColorSpan(ctx.tone(R.color.muted)),end,text.length,0)}}
  fun sizeOf(m:id.ac.ecg.mobileedge.data.ModelItem)=java.io.File(m.folder,"model.tflite").length()/1048576.0
  fun seeds(name:String,items:List<id.ac.ecg.mobileedge.data.ModelItem>){
   val sorted=items.sortedBy{modelSeedFor(it.id)?:it.id}
   val rows=sorted.map{m->
    val dtype=m.metadata.optString("quantization").let{if(it=="float32")"FP32" else it.ifBlank{"—"}}
    val note=if(stream)StreamProfile.rejection(m)?.let{"\nTidak tersedia untuk Stream"}?:"" else ""
    "Seed ${modelSeedFor(m.id)?:"—"}\n$dtype · ${m.classes.size} kelas · ${"%.2f".format(locale,sizeOf(m))} MiB\n${m.classes.joinToString(" · ")}$note"
   }
   val current=sorted.indexOfFirst{it.id==s.modelId}
   BlurDialogBuilder(ctx).setTitle(modelTitle(sorted.first().id,false))
    .setSingleChoiceItems(rows.map(::styled).toTypedArray(),current){dialog,i->dialog.dismiss();vm.chooseModel(sorted[i].id)}
    .setNegativeButton("Kembali"){_,_->showModelPicker()}.show()
  }
  val labels=families.map{(name,items)->
   val full=modelTitle(items.first().id,false)
   "$full\n${items.size} seed · ${"%.2f".format(locale,sizeOf(items.first()))} MiB"+if(items.any{it.id==s.modelId})" · dipilih" else ""
  }
  BlurDialogBuilder(ctx).setTitle("Pilih arsitektur model")
   .setItems(labels.map(::styled).toTypedArray()){_,i->families[i].let{(name,items)->seeds(name,items)}}
   .setNegativeButton("Batal",null).show()
 }
 override fun onDestroyView(){binding=null;threadChoices=emptyList();chipThreads.clear();super.onDestroyView()}
}
