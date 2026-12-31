package org.aquejuguem.app;

public class Shelf {
    public long id;
    public String username;
    public long lastSync;
    public int count;

    public Shelf(long id, String username, long lastSync, int count) {
        this.id = id;
        this.username = username;
        this.lastSync = lastSync;
        this.count = count;
    }
}
