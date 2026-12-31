package org.aquejuguem.app;

import java.util.ArrayList;

public class GameTags {
    public ArrayList<String> categories = new ArrayList<>();
    public ArrayList<String> mechanics = new ArrayList<>();
    public ArrayList<String> families = new ArrayList<>();
    public ArrayList<String> designers = new ArrayList<>();
    public ArrayList<String> publishers = new ArrayList<>();

    public boolean isEmpty() {
        return categories.isEmpty() && mechanics.isEmpty() && families.isEmpty()
                && designers.isEmpty() && publishers.isEmpty();
    }
}
