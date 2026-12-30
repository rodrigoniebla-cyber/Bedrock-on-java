package dev.editionswitch.core;

/** Which edition a mod is turned on for. */
public enum Rule {
    BOTH, JAVA, BEDROCK;

    public boolean allows(Edition edition) {
        return this == BOTH || (this == JAVA) == (edition == Edition.JAVA);
    }
}
