package ca.cinexpresso.importer.models;

public class Genre {
	private Integer genreId;	// INT			PK  AUTO_INCREMENT
	private Integer tmdbId;		// INT				UNIQUE
	private String name;		// VARCHAR(40)		NOT NULL
	private String slug;		// VARCHAR(40)		NOT NULL
	private boolean isNiche;	// TINYINT(1)		DEFAULT = 0
	private String source;		// VARCHAR(40)		** DEFAULT = TMDB ???? **
	public Integer getGenreId() {
		return genreId;
	}
	public String getName() {
		return name;
	}
	public void setName(String name) {
		this.name = name;
	}
	public Integer getTmdbId() {
		return tmdbId;
	}
	public void setTmdbId(Integer tmdbId) {
		this.tmdbId = tmdbId;
	}
	public String getSlug() {
		return slug;
	}
	public void setSlug(String slug) {
		this.slug = slug;
	}
	public boolean isNiche() {
		return isNiche;
	}
	public void setNiche(boolean isNiche) {
		this.isNiche = isNiche;
	}
	public String getSource() {
		return source;
	}
	public void setSource(String source) {
		this.source = source;
	}
	
	
}
