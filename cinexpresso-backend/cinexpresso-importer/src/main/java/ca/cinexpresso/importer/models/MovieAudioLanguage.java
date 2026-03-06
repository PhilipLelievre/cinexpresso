package ca.cinexpresso.importer.models;

public class MovieAudioLanguage {
								//				PK Composite
	private Integer movieId;	//	INT			|	FK
	private String languageId;	//	CHAR(2)		|	FK
	private boolean isPrimary;	//	TINYINT(1)			DEFAULT = 0
	public Integer getMovieId() {
		return movieId;
	}
	public void setMovieId(Integer movieId) {
		this.movieId = movieId;
	}
	public String getLanguageId() {
		return languageId;
	}
	public void setLanguageId(String languageId) {
		this.languageId = languageId;
	}
	public boolean isPrimary() {
		return isPrimary;
	}
	public void setPrimary(boolean isPrimary) {
		this.isPrimary = isPrimary;
	}
}
