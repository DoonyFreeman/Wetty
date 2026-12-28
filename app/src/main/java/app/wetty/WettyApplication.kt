package app.wetty

import android.app.Application

class WettyApplication : Application() {
    // The activity and reminder receiver must share one DataStore for the profile file.
    internal val profileStore by lazy { ProfileStore(this) }
}
