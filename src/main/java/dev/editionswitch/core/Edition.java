package dev.editionswitch.core;

public enum Edition {
    JAVA, BEDROCK;

    public Edition other() {
        return this == JAVA ? BEDROCK : JAVA;
    }
}
