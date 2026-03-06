package ca.cinexpresso.importer.models;

// SQL -> Movie_Genres
public class MovieGenreRT {
								//		PK (Composite)
	private Integer movieId;	// INT	|	FK
	private Integer genreId;	// INT	|	FK
	public Integer getMovieId() {
		return movieId;
	}
	public void setMovieId(Integer movieId) {
		this.movieId = movieId;
	}
	public Integer getGenreId() {
		return genreId;
	}
	public void setGenreId(Integer genreId) {
		this.genreId = genreId;
	}
}
