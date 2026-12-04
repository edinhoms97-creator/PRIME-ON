package com.primeon.app.ui;

import com.primeon.app.net.Repository;

/** Convenience base class: subclasses only handle success. */
public abstract class Call<T> implements Repository.Callback<T> {

    public void onError(String message) {
        // Subclasses may override.
    }
}
