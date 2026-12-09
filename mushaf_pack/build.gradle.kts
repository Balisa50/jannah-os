plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName.set("mushaf_pack")
    dynamicDelivery {
        // Downloaded from Google Play the first time the Mushaf is opened.
        deliveryType.set("on-demand")
    }
}
