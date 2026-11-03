package app.olauncher.helper

import androidx.navigation.NavOptions
import app.olauncher.R
import app.olauncher.data.Prefs

object DrawerTransition {
    val labels = listOf(R.string.transition_instant, R.string.transition_fade, R.string.transition_slide)

    /** Animations used when the drawer opens (and closes), from the Transition Style setting. */
    fun navOptions(prefs: Prefs): NavOptions {
        val builder = NavOptions.Builder()
        when (prefs.drawerTransition) {
            1 -> builder.setEnterAnim(R.anim.fade_enter).setExitAnim(R.anim.fade_exit)
                .setPopEnterAnim(R.anim.fade_enter).setPopExitAnim(R.anim.fade_exit)

            // The drawer slides up while home fades away (no app names left showing above it), and the reverse on close
            2 -> builder.setEnterAnim(R.anim.drawer_slide_up_enter).setExitAnim(R.anim.home_fade_out)
                .setPopEnterAnim(R.anim.home_fade_in).setPopExitAnim(R.anim.drawer_slide_down_exit)

            else -> builder.setEnterAnim(R.anim.none).setExitAnim(R.anim.none)
                .setPopEnterAnim(R.anim.none).setPopExitAnim(R.anim.none)
        }
        return builder.build()
    }
}
