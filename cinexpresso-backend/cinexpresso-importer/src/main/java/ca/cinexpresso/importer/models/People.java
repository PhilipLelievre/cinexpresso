package ca.cinexpresso.importer.models;

public class People {
	
	private Integer personId;	// INT			PK	AUTO_INCREMENT
	private Integer tmdbId;		// INT				UNIQUE
	private String name;		// VARCHAR(200)		NOT NULL
	private String birthday; 	// DATE				"YYYY-MM-DD"
	private String deathday; 	// DATE				"YYYY-MM-DD"
	private String biography;	// TEXT
	private String profilePath;	// VARCHAR(250)
	private String originalName;// VARCHAR(200)
	private Integer gender;		// TINYINT
	// --- v2 additions ---
    private String placeOfBirth;        // VARCHAR(100)
    private String homepage;             // VARCHAR(255)
    private String knownForDepartment;   // VARCHAR(20)
    private Double popularity;           // DECIMAL(8,3)
    private String imdbId;                // CHAR(9)
    
	public Integer getPersonId() {
		return personId;
	}
	public Integer getTmdbId() {
		return tmdbId;
	}
	public void setTmdbId(Integer tmdbId) {
		this.tmdbId = tmdbId;
	}
	public String getName() {
		return name;
	}
	public void setName(String name) {
		this.name = name;
	}
	public String getBirthday() {
		return birthday;
	}
	public void setBirthday(String birthday) {
		this.birthday = birthday;
	}
	public String getDeathday() {
		return deathday;
	}
	public void setDeathday(String deathday) {
		this.deathday = deathday;
	}
	public String getBiography() {
		return biography;
	}
	public void setBiography(String biography) {
		this.biography = biography;
	}
	public String getProfilePath() {
		return profilePath;
	}
	public void setProfilePath(String profilePath) {
		this.profilePath = profilePath;
	}
	public String getOriginalName() {
		return originalName;
	}
	public void setOriginalName(String originalName) {
		this.originalName = originalName;
	}
	public Integer getGender() {
		return gender;
	}
	public void setGender(Integer gender) {
		this.gender = gender;
	}
	public String getPlaceOfBirth() {
        return placeOfBirth;
    }

    public void setPlaceOfBirth(String placeOfBirth) {
        this.placeOfBirth = placeOfBirth;
    }

    public String getHomepage() {
        return homepage;
    }

    public void setHomepage(String homepage) {
        this.homepage = homepage;
    }

    public String getKnownForDepartment() {
        return knownForDepartment;
    }

    public void setKnownForDepartment(String knownForDepartment) {
        this.knownForDepartment = knownForDepartment;
    }

    public Double getPopularity() {
        return popularity;
    }

    public void setPopularity(Double popularity) {
        this.popularity = popularity;
    }

    public String getImdbId() {
        return imdbId;
    }

    public void setImdbId(String imdbId) {
        this.imdbId = imdbId;
    }

}
