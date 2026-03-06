package ca.cinexpresso.importer.models;

public class Job {
	private Integer jobId;		// INT 			PK	AUTO_INCREMENT
	private String name;		// VARCHAR(100)		NOT NULL
	private String description;	// TEXT
	private String department;	// VARCHAR(100)
	public Integer getJobId() {
		return jobId;
	}
	public String getName() {
		return name;
	}
	public void setName(String name) {
		this.name = name;
	}
	public String getDescription() {
		return description;
	}
	public void setDescription(String description) {
		this.description = description;
	}
	public String getDepartment() {
		return department;
	}
	public void setDepartment(String department) {
		this.department = department;
	}
}
