package com.toukirstudio.accentcoach.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.domain.model.WeakArea

@Composable
fun weakAreaLabel(area: WeakArea): String = stringResource(
    when (area) {
        WeakArea.SCHWA_REDUCTION -> R.string.weak_area_schwa
        WeakArea.FLAP_T -> R.string.weak_area_flap_t
        WeakArea.RHOTIC_R -> R.string.weak_area_rhotic_r
        WeakArea.VOWEL_CONTRAST -> R.string.weak_area_vowel_contrast
        WeakArea.TH_SOUND -> R.string.weak_area_th_sound
        WeakArea.V_VS_W -> R.string.weak_area_v_vs_w
        WeakArea.WORD_STRESS -> R.string.weak_area_word_stress
        WeakArea.INTONATION -> R.string.weak_area_intonation
        WeakArea.RHYTHM_TIMING -> R.string.weak_area_rhythm_timing
        WeakArea.LINKING -> R.string.weak_area_linking
        WeakArea.CONSONANT_CLUSTER -> R.string.weak_area_consonant_cluster
        WeakArea.ASPIRATION -> R.string.weak_area_aspiration
    }
)
