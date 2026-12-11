package com.tfort.indieboost;

public final class IndieBoostPromotion {
    public final long promotionId;
    public final long appId;
    public final String name;
    public final String category;
    public final String description;
    public final String logoUrl;
    public final String storeUrl;
    public final long expiresAtEpochMs;
    public final String deliveryToken;

    public IndieBoostPromotion(long promotionId, long appId, String name, String category,
                               String description, String logoUrl, String storeUrl,
                               long expiresAtEpochMs, String deliveryToken) {
        this.promotionId = promotionId;
        this.appId = appId;
        this.name = name;
        this.category = category;
        this.description = description;
        this.logoUrl = logoUrl;
        this.storeUrl = storeUrl;
        this.expiresAtEpochMs = expiresAtEpochMs;
        this.deliveryToken = deliveryToken;
    }

    public boolean isExpired() { return expiresAtEpochMs > 0 && System.currentTimeMillis() >= expiresAtEpochMs; }
}
