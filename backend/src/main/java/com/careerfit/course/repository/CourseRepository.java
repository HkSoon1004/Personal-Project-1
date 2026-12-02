package com.careerfit.course.repository;

import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CourseCategory;
import java.util.List;
import java.util.Optional;

/** 과정 저장소. 지금은 메모리 구현을 쓰고, DB를 붙일 때 JDBC 구현으로 바꾼다. */
public interface CourseRepository {

    /** 새 과정을 저장하고 id가 붙은 과정을 돌려준다. */
    Course save(Course course);

    /** 이미 저장된 과정을 바꾼 값으로 덮어쓴다. */
    Course update(Course course);

    Optional<Course> findById(long id);

    /**
     * 공개된 과정을 id 순으로 돌려준다.
     *
     * @param category null이면 모든 분야
     */
    List<Course> findPublic(CourseCategory category);

    /** 비공개를 포함한 모든 과정 (관리자 화면용), id 순 */
    List<Course> findAll();
}
