package ca.cinexpresso.importer.models;

// SQL -> Parent_Genre_Relations
public class ParentGenreRT {
								//	PK (Composite)
	private Integer childId;	//	|	FK
	private Integer parentId;	//	|	FK
	public Integer getChildId() {
		return childId;
	}
	public void setChildId(Integer childId) {
		this.childId = childId;
	}
	public Integer getParentId() {
		return parentId;
	}
	public void setParentId(Integer parentId) {
		this.parentId = parentId;
	}

}
