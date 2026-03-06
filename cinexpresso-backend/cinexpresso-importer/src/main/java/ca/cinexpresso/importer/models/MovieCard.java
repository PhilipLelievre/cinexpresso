package ca.cinexpresso.importer.models;
// SQL -> MovieCard_Translations
public class MovieCard {	
								//				PK (Composite)
    private Integer movieId;	// INT			|	FK
    private String localeLangId;// CHAR(5)		|	FK	"en-US"
    private String title;		// VARCHAR(200)			NOT NULL
    private String overview;	// TEXT
    private String tagline;		// VARCHAR(255)
    private boolean original;	// TINYINT(1)			DEFAULT 0
    
	public int getMovieId() {
		return movieId;
	}
	public void setMovieId(Integer movieId) {
		this.movieId = movieId;
	}
	public String getLocaleLangId() {
		return localeLangId;
	}
	public void setLocaleLangId(String localeLangId) {
		this.localeLangId = localeLangId;
	}
	public String getTitle() {
		return title;
	}
	public void setTitle(String title) {
		this.title = title;
	}
	public String getOverview() {
		return overview;
	}
	public void setOverview(String overview) {
		this.overview = overview;
	}
	public String getTagline() {
		return tagline;
	}
	public void setTagline(String tagline) {
		this.tagline = tagline;
	}
	public boolean isOriginal() {
		return original;
	}
	public void setOriginal(boolean original) {
		this.original = original;
	}
}
