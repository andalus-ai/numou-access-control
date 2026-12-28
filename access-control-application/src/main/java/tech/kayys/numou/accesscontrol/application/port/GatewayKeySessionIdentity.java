package tech.kayys.numou.accesscontrol.application.port;

import java.util.Objects;

/** Gateway principal and exact signing-key generation carried from trusted ingress. */
public record GatewayKeySessionIdentity(String gatewayId, String keyId, long generation) {
    public GatewayKeySessionIdentity {
        gatewayId = require(gatewayId); keyId = require(keyId);
        if (generation < 1) throw new IllegalArgumentException("Gateway key generation must be positive");
    }
    private static String require(String v) {
        Objects.requireNonNull(v); String n=v.trim();
        if(n.isEmpty()||n.length()>512||n.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Gateway identity must be bounded non-blank text");
        return n;
    }
}
