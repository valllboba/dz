package lab5.imdb.model;

/**
 * Тимчасовий потік відеоповтору (трейлера) для фільму.
 * Навмисно НЕ реалізує Serializable, бо це тимчасовий сесійний ресурс,
 * тому в класі Movie відповідне поле позначене модифікатором transient.
 */
public class VideoReplayStream {
    private final String streamUrl;
    private final int bitrateKbps;
    private final boolean active;

    public VideoReplayStream(String streamUrl, int bitrateKbps, boolean active) {
        this.streamUrl = streamUrl;
        this.bitrateKbps = bitrateKbps;
        this.active = active;
    }

    public String getStreamUrl() {
        return streamUrl;
    }

    public int getBitrateKbps() {
        return bitrateKbps;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public String toString() {
        return String.format("%s (%d kbps, %s)",
                streamUrl, bitrateKbps, active ? "активний" : "зупинений");
    }
}
