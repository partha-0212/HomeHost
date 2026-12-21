package com.homehost.redmipad;

import com.facebook.react.ReactApplication;
import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.Promise;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.ReactContextBaseJavaModule;
import com.facebook.react.bridge.ReactMethod;
import com.facebook.react.bridge.WritableMap;
import com.facebook.react.module.annotations.ReactModule;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Narrow bridge used only by Little World to persist its two pet-state records.
 * It exposes no filesystem path, browsing, arbitrary preference access or native
 * command API. All disk I/O runs off the React Native/UI thread.
 */
@ReactModule(name = LittleWorldPetStorageModule.NAME)
public final class LittleWorldPetStorageModule extends ReactContextBaseJavaModule {
    public static final String NAME = "HomeHostPetStorage";

    private final ExecutorService ioExecutor =
            Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "HomeHostPetStorage");
                thread.setDaemon(true);
                return thread;
            });

    private volatile LittleWorldPetStorage storage;
    private volatile IOException initializationFailure;

    public LittleWorldPetStorageModule(ReactApplicationContext context) {
        super(context);
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public Map<String, Object> getConstants() {
        Map<String, Object> constants = new HashMap<>();
        constants.put("isPersistent", true);
        constants.put("maxValueBytes", LittleWorldPetStorage.MAX_VALUE_BYTES);
        return constants;
    }

    @ReactMethod
    public void getItem(String key, Promise promise) {
        execute(promise, () -> promise.resolve(store().getItem(key)));
    }

    @ReactMethod
    public void setItem(String key, String value, Promise promise) {
        execute(promise, () -> {
            store().setItem(key, value);
            promise.resolve(null);
        });
    }

    @ReactMethod
    public void removeItem(String key, Promise promise) {
        execute(promise, () -> {
            store().removeItem(key);
            promise.resolve(null);
        });
    }

    private LittleWorldPetStorage store() throws IOException {
        LittleWorldPetStorage current = storage;
        if (current != null) return current;
        IOException failure = initializationFailure;
        if (failure != null) throw failure;
        synchronized (this) {
            if (storage != null) return storage;
            if (initializationFailure != null) throw initializationFailure;
            try {
                storage = new LittleWorldPetStorage(
                        getReactApplicationContext().getNoBackupFilesDir());
                return storage;
            } catch (IOException error) {
                initializationFailure = error;
                throw error;
            }
        }
    }

    private void execute(Promise promise, StorageOperation operation) {
        try {
            ioExecutor.execute(() -> {
                try {
                    operation.run();
                } catch (IllegalArgumentException invalidKey) {
                    promise.reject("E_INVALID_KEY", invalidKey.getMessage(), invalidKey);
                } catch (IOException storageError) {
                    promise.reject("E_PET_STORAGE", storageError.getMessage(), storageError);
                } catch (RuntimeException unexpected) {
                    promise.reject("E_PET_STORAGE", "Little World storage is unavailable.", unexpected);
                }
            });
        } catch (RuntimeException executorUnavailable) {
            promise.reject("E_PET_STORAGE", "Little World storage is unavailable.", executorUnavailable);
        }
    }

    @Override
    public void invalidate() {
        ioExecutor.shutdown();
        super.invalidate();
    }

    private interface StorageOperation {
        void run() throws IOException;
    }
}
