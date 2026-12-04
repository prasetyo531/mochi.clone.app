package id.pras.kembar;

import android.app.Application;
import android.content.Context;

import id.pras.kembar.engine.CloneEngine;

/**
 * Application class. Engine harus diinisialisasi di attachBaseContext,
 * karena setiap aplikasi virtual juga berjalan di proses milik aplikasi ini.
 */
public class App extends Application {

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        CloneEngine.attach(base);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        CloneEngine.create();
    }
}
