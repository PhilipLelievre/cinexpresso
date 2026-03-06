package ca.cinexpresso.importer.models;

public class PeopleAlternativeName {
    // --- v2 additions ---
    private String name;        // VARCHAR(200) PK
    private Integer personId;   // INT FK -> Peoples.person_id
    
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getPersonId() {
        return personId;
    }

    public void setPersonId(Integer personId) {
        this.personId = personId;
    }
}
