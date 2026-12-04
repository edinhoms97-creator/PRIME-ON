package com.primeon.app.ui;

import com.primeon.app.model.Programme;
import com.primeon.app.net.Repository;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * "Now playing" of the channel cards: asks the server for the short guide of a channel
 * once and keeps the current programme in memory, so the TV grid can show the programme
 * title and its progress bar without loading the whole guide.
 */
final class Epg {

    interface Listener {
        void onProgramme(int streamId, Programme programme);
    }

    private final HomeActivity home;
    private final Listener listener;
    /**
     * How many channels may be asked for in one session. The server answers one request per
     * channel and the repository shares its threads with the catalogue loads, so the guide is
     * fetched for the first channels the user looks at and the other cards show only the name.
     */
    private static final int MAX_CHANNELS = 30;

    private final Map<Integer, Programme> now = new HashMap<Integer, Programme>();
    private final Set<Integer> requested = new HashSet<Integer>();

    Epg(HomeActivity home, Listener listener) {
        this.home = home;
        this.listener = listener;
    }

    void request(final int streamId) {
        if (streamId == 0 || requested.size() >= MAX_CHANNELS || !requested.add(streamId)) {
            return;
        }
        Repository.get(home).shortEpg(streamId, new Call<List<Programme>>() {
            public void onResult(List<Programme> result) {
                Programme programme = currentOf(result);
                if (programme != null) {
                    now.put(streamId, programme);
                    if (listener != null) {
                        listener.onProgramme(streamId, programme);
                    }
                }
            }

            public void onError(String message) {
                // channels without a guide: the card shows only the name
            }
        });
    }

    Programme get(int streamId) {
        return now.get(streamId);
    }

    void clear() {
        now.clear();
        requested.clear();
    }

    /** The programme that is on now (by time, or the one flagged by the server). */
    static Programme currentOf(List<Programme> list) {
        if (list == null) {
            return null;
        }
        long time = System.currentTimeMillis();
        for (Programme p : list) {
            if (p.isCurrent(time)) {
                return p;
            }
        }
        for (Programme p : list) {
            if (p.nowPlaying) {
                return p;
            }
        }
        return null;
    }

    /** 0..1: how much of the programme has already been shown; -1 when unknown. */
    static float fraction(Programme programme) {
        if (programme == null || !programme.hasTimes()) {
            return -1f;
        }
        long time = System.currentTimeMillis();
        float value = (time - programme.start) / (float) (programme.stop - programme.start);
        return Math.max(0f, Math.min(1f, value));
    }
}
