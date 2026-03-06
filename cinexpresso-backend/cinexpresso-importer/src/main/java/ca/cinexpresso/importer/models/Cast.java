package ca.cinexpresso.importer.models;

public class Cast {
									//				PK (Composite)
	private Integer movieId;		//	INT			|	FK
	private Integer personId;		//	INT			|	FK
	private String characterName;	//	VARCHAR(200)|
	private Integer castOrder;		//	SMALLINT
	public Integer getMovieId() {
		return movieId;
	}
	public void setMovieId(Integer movieId) {
		this.movieId = movieId;
	}
	public Integer getPersonId() {
		return personId;
	}
	public void setPersonId(Integer personId) {
		this.personId = personId;
	}
	public String getCharacterName() {
		return characterName;
	}
	public void setCharacterName(String characterName) {
		this.characterName = characterName;
	}
	public Integer getCastOrder() {
		return castOrder;
	}
	public void setCastOrder(Integer castOrder) {
		this.castOrder = castOrder;
	}
}
