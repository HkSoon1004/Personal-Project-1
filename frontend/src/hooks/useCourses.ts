import { useQuery } from "@tanstack/react-query";
import { fetchCourse, fetchCourses } from "../api/courses";

// 과정 데이터는 TanStack Query로 받는다.
// 같은 queryKey는 한 번 받아 두고 여러 화면이 함께 쓰므로, 메인 → 목록으로 이동해도 다시 기다리지 않는다.

export function useCourses() {
  return useQuery({ queryKey: ["courses"], queryFn: fetchCourses });
}

export function useCourse(courseId: number) {
  return useQuery({
    queryKey: ["courses", courseId],
    queryFn: () => fetchCourse(courseId),
    // 숫자가 아닌 주소(/courses/abc)는 요청하지 않는다.
    enabled: Number.isInteger(courseId) && courseId > 0,
  });
}
