package com.careerfit.course.repository;

import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CourseCategory;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * 메모리 저장소. 서버를 재시작하면 등록한 과정이 사라진다.
 * TreeMap이라 id 순서가 유지된다. 여러 요청이 동시에 써도 안전하도록 메서드를 synchronized로 묶었다.
 */
public class InMemoryCourseRepository implements CourseRepository {

    private final Map<Long, Course> coursesById = new TreeMap<>();
    private long sequence = 0;

    @Override
    public synchronized Course save(Course course) {
        Course saved = course.withId(++sequence);
        coursesById.put(saved.getId(), saved);
        return saved;
    }

    @Override
    public synchronized Course update(Course course) {
        if (!coursesById.containsKey(course.getId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "과정을 찾을 수 없습니다.");
        }
        coursesById.put(course.getId(), course);
        return course;
    }

    @Override
    public synchronized List<Course> findAll() {
        return List.copyOf(coursesById.values());
    }

    @Override
    public synchronized Optional<Course> findById(long id) {
        return Optional.ofNullable(coursesById.get(id));
    }

    @Override
    public synchronized List<Course> findPublic(CourseCategory category) {
        return coursesById.values().stream()
                .filter(Course::isPublic)
                .filter(course -> category == null || course.getCategory() == category)
                .toList();
    }
}
