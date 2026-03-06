package ca.cinexpresso.importer.models;

public class MovieCountryRT {
								//			PK (Composite)
	private Integer movieId;	// INT		|	FK
	private String countryId;	// CHAR(2)	|	FK
	private boolean isOriginal;
	public Integer getMovieId() {
		return movieId;
	}
	public void setMovieId(Integer movieId) {
		this.movieId = movieId;
	}
	public String getCountryId() {
		return countryId;
	}
	public void setCountryId(String countryId) {
		this.countryId = countryId;
	}
	public boolean isOriginal() {
		return isOriginal;
	}
	public void setOriginal(boolean isOriginal) {
		this.isOriginal = isOriginal;
	}
}
