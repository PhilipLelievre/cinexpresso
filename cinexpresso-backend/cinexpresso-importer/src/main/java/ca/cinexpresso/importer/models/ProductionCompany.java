package ca.cinexpresso.importer.models;

public class ProductionCompany {
	private Integer companyId;		// INT			PK 	AUTO_INCREMENT
	private Integer tmdbId;			// INT				UNIQUE
	private String name;			// VARCHAR(200)		NOT NULL
	private String originCountry;	// CHAR(2)		FK
	
    // --- v2 additions ---
    private String logoPath;         // VARCHAR(255)
    private String homepage;         // VARCHAR(255)
    private String headquarters;     // VARCHAR(150)
    private Integer parentCompanyId; // INT FK -> Production_Companies.company_id

    
	public Integer getCompanyId() {
		return companyId;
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
	public String getOriginCountry() {
		return originCountry;
	}
	public void setOriginCountry(String originCountry) {
		this.originCountry = originCountry;
	}
	
    public String getLogoPath() { return logoPath; }
    public void setLogoPath(String logoPath) { this.logoPath = logoPath; }

    public String getHomepage() { return homepage; }
    public void setHomepage(String homepage) { this.homepage = homepage; }

    public String getHeadquarters() { return headquarters; }
    public void setHeadquarters(String headquarters) { this.headquarters = headquarters; }

    public Integer getParentCompanyId() { return parentCompanyId; }
    public void setParentCompanyId(Integer parentCompanyId) { this.parentCompanyId = parentCompanyId; }
}
