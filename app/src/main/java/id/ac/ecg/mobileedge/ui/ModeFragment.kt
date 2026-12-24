package id.ac.ecg.mobileedge.ui
import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import id.ac.ecg.mobileedge.R
class ModeFragment:Fragment(R.layout.fragment_mode){
 private val vm:EvaluationViewModel by activityViewModels()
 override fun onResume(){super.onResume();if(vm.controller.unresolved && findNavController().currentDestination?.id==R.id.modeFragment)findNavController().navigate(R.id.processFragment)}
 override fun onViewCreated(view:View,savedInstanceState:Bundle?){
  view.findViewById<View>(R.id.batchMode).setOnClickListener{if(vm.chooseMode(ProcessingMode.BATCH))findNavController().navigate(R.id.evaluateFragment)}
  view.findViewById<View>(R.id.streamMode).setOnClickListener{if(vm.chooseMode(ProcessingMode.STREAM))findNavController().navigate(R.id.streamFragment)}
  val theme=view.findViewById<com.google.android.material.button.MaterialButton>(R.id.themeChoice)
  theme.text=ThemeChoice.labels[ThemeChoice.index(requireContext())]
  theme.contentDescription="Tema tampilan: ${theme.text}"
  theme.setOnClickListener{
   val ctx=requireContext();var picked=ThemeChoice.index(ctx)
   BlurDialogBuilder(ctx).setTitle("Tema tampilan").setSingleChoiceItems(ThemeChoice.labels.toTypedArray(),picked){_,i->picked=i}
    .setNegativeButton("Batal",null).setPositiveButton("Terapkan"){_,_->if(!vm.state.value.busy && picked!=ThemeChoice.index(ctx))ThemeChoice.choose(ctx,picked)}.show()
  }
 }
}
