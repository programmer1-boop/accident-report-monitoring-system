package com.example.accidentreportandmonitoringsystem.maps;

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.util.MapTileIndex;

public final class ArmsMapTileSources {
    private static final OnlineTileSourceBase SATELLITE = new OnlineTileSourceBase(
            "Esri World Imagery",
            0,
            18,
            256,
            "",
            new String[]{"https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"}
    ) {
        @Override
        public String getTileURLString(long tileIndex) {
            return getBaseUrl()
                    + MapTileIndex.getZoom(tileIndex) + "/"
                    + MapTileIndex.getY(tileIndex) + "/"
                    + MapTileIndex.getX(tileIndex);
        }
    };

    private ArmsMapTileSources() {}

    public static OnlineTileSourceBase satellite() {
        return SATELLITE;
    }
}
