package com.gainscha.sdk.demo;

import android.app.Application;
import android.util.Log;
import android.widget.Toast;

import com.gainscha.sdk2.ConnectionListener;
import com.gainscha.sdk2.Printer;
import com.gainscha.sdk2.PrinterResponse;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @author mxlei
 * @date 2021/12/7
 */
public class App extends Application {

    public static Application app;

    @Override
    public void onCreate() {
        super.onCreate();
        app = this;
        // enable log
        Printer.setLogEnable(true, null);
    }

}
