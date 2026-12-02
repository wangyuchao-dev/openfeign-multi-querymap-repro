package dev.wangyuchao.openfeign.repro;

/**
 * Query object #1. Plain POJO with getters — intentionally not a record, so that this
 * reproduction is not confused with the separate record-encoding issue
 * (spring-cloud/spring-cloud-openfeign#1266).
 */
public class UserQuery {

    private String name;

    private Integer status;

    public UserQuery() {
    }

    public UserQuery(String name, Integer status) {
        this.name = name;
        this.status = status;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

}
