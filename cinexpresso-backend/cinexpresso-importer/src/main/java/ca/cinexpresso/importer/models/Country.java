package ca.cinexpresso.importer.models;

public class Country {
    private String iso2;	// CHAR(2) PK
    private String name;	// VARCHAR(50)	NOT NULL

    public String getIso2() { return iso2; }
    public void setIso2(String iso2) { this.iso2 = iso2; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
