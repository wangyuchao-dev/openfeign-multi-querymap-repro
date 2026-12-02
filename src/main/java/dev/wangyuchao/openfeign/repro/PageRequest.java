package dev.wangyuchao.openfeign.repro;

/**
 * Query object #2 — pagination parameters. These are the ones that get silently dropped.
 */
public class PageRequest {

    private Long current;

    private Long size;

    public PageRequest() {
    }

    public PageRequest(Long current, Long size) {
        this.current = current;
        this.size = size;
    }

    public Long getCurrent() {
        return current;
    }

    public void setCurrent(Long current) {
        this.current = current;
    }

    public Long getSize() {
        return size;
    }

    public void setSize(Long size) {
        this.size = size;
    }

}
