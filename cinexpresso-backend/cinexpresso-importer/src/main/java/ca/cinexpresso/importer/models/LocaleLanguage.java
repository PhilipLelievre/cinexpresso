package ca.cinexpresso.importer.models;

public class LocaleLanguage {
	private String code;		// CHAR(5) PK
	private String languageId;	// CHAR(2) FK ISO 639_1
	private String region;		// CHAR(2)
	private String name;		// VARCHAR(40)			NOT NULL*
	public String getCode() {
		return code;
	}
	public void setCode(String code) {
		this.code = code;
	}
	public String getLanguageId() {
		return languageId;
	}
	public void setLanguageId(String languageId) {
		this.languageId = languageId;
	}
	public String getRegion() {
		return region;
	}
	public void setRegion(String region) {
		this.region = region;
	}
	public String getName() {
		return name;
	}
	public void setName(String name) {
		this.name = name;
	}
	
}
