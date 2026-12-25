package com.kano.tv.quake;

import android.app.Application;
import android.content.Context;

public final class QuakeApp extends Application {
    private static Context sContext;

    @Override
    public void onCreate() {
        super.onCreate();
        sContext = getApplicationContext();

        A11yAutoEnable.enableIfPossible(this);

        QuakeHistory.seedReceived(this);

        IpLocator.maybeLocate(this);
    }

    public static Context ctx() {
        return sContext;
    }
}
