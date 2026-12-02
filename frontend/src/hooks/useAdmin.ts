import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  changeCohortStatus,
  createCohort,
  createCourse,
  fetchAdminCohorts,
  fetchAdminCourse,
  fetchAdminCourses,
  updateCohort,
  updateCourse,
  type CohortInput,
  type CourseInput,
} from "../api/admin";
import type { CohortStatus } from "../api/courses";

// 관리자 화면의 서버 데이터. 저장(mutation)에 성공하면 관련 목록을 "오래됨"으로 표시해 다시 받아 오게 한다.
// ["admin", ...]은 관리자 화면, ["courses", ...]는 사용자 화면(메인·목록·상세)의 데이터다.

export function useAdminCourses() {
  return useQuery({ queryKey: ["admin", "courses"], queryFn: fetchAdminCourses });
}

export function useAdminCourse(courseId: number | null) {
  return useQuery({
    queryKey: ["admin", "courses", courseId],
    queryFn: () => fetchAdminCourse(courseId!),
    enabled: courseId !== null,
    // 수정 폼은 항상 최신 내용으로 채운다.
    staleTime: 0,
  });
}

export function useAdminCohorts(filter: { courseId?: number; status?: CohortStatus }) {
  return useQuery({ queryKey: ["admin", "cohorts", filter], queryFn: () => fetchAdminCohorts(filter) });
}

/** 과정이나 기수가 바뀌면 관리자 목록과 사용자 화면을 모두 새로 받는다. */
function useInvalidateCourseData() {
  const queryClient = useQueryClient();
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: ["admin"] }),
      queryClient.invalidateQueries({ queryKey: ["courses"] }),
    ]);
}

export function useSaveCourse() {
  const invalidate = useInvalidateCourseData();
  return useMutation({
    mutationFn: ({ courseId, input }: { courseId: number | null; input: CourseInput }) =>
      courseId === null ? createCourse(input) : updateCourse(courseId, input),
    onSuccess: invalidate,
  });
}

export function useSaveCohort() {
  const invalidate = useInvalidateCourseData();
  return useMutation({
    mutationFn: ({ cohortId, input }: { cohortId: number | null; input: CohortInput }) =>
      cohortId === null ? createCohort(input) : updateCohort(cohortId, input),
    onSuccess: invalidate,
  });
}

export function useChangeCohortStatus() {
  const invalidate = useInvalidateCourseData();
  return useMutation({
    mutationFn: ({ cohortId, status }: { cohortId: number; status: CohortStatus }) =>
      changeCohortStatus(cohortId, status),
    onSuccess: invalidate,
  });
}
