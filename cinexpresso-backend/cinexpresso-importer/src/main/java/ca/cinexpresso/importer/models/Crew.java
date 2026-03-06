package ca.cinexpresso.importer.models;

public class Crew {
									//				PK (Composite)
	private Integer movieId;		//	INT			|	FK
	private Integer personId;		//	INT			|	FK
	private Integer jobId;			//	INT			|	FK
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
	public Integer getJobId() {
		return jobId;
	}
	public void setJobId(Integer jobId) {
		this.jobId = jobId;
	}

}
