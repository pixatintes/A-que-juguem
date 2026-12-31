package org.aquejuguem.app;

public class GameItem {
    public long id;
    public int bggId;
    public String name;
    public int year;
    public String imageUrl;
    public String thumbUrl;
    public int minPlayers;
    public int maxPlayers;
    public int playTime;
    public int minAge;
    public float bggAvg;
    public int bggRank;
    public float weight;
    public String type;
    public String bestPlayers;
    public String recPlayers;
    public float userRating;
    public int numplays;
    public String usernames;
    public boolean own;
    public boolean wishlist;
    public boolean fortrade;
    public boolean preordered;

    public int playersLabelMin() {
        return minPlayers;
    }
}
