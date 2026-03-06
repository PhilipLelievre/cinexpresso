package ca.cinexpresso.importer.models;

// SQL -> Movie_Companies
public class MovieCompanyRT {
								//		PK (Composite)
	private Integer movieId;	// INT	|	FK
	private Integer companyId;	// INT	|	FK
	public Integer getMovieId() {
		return movieId;
	}
	public void setMovieId(Integer movieId) {
		this.movieId = movieId;
	}
	public Integer getCompanyId() {
		return companyId;
	}
	public void setCompanyId(Integer companyId) {
		this.companyId = companyId;
	}
}
