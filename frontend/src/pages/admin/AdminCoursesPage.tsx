import { useState, type FormEvent } from "react";
import type { AdminCourse, CourseInput } from "../../api/admin";
import { errorMessage } from "../../api/client";
import {
  Field,
  FormMessage,
  RowsEditor,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
  textareaClass,
} from "../../components/AdminForm";
import { ErrorState, LoadingState } from "../../components/QueryState";
import { useAdminCourse, useAdminCourses, useSaveCourse } from "../../hooks/useAdmin";
import { CATEGORIES, CATEGORY_LABEL } from "../../utils/course";

// A-02 과정 관리. 원본 시안: docs/design/stitch/a_02_admin_courses/code.html
// 왼쪽 목록에서 "수정"을 누르면 오른쪽 폼에 그 과정을 불러오고, "과정 등록"을 누르면 빈 폼이 된다.
// 비공개 처리는 폼의 "과정 공개"를 끄고 저장한다 (PUT /api/admin/courses/{id}).

const EMPTY_COURSE: CourseInput = {
  title: "",
  category: "BACKEND",
  summary: "",
  lead: "",
  description: "",
  highlights: [],
  tools: [],
  curriculum: [],
  targetAudience: "",
  faq: [],
  isPublic: false,
};

/** "new"는 새 과정 등록, 숫자는 그 과정 수정 */
type Selection = "new" | number;

export default function AdminCoursesPage() {
  const [selection, setSelection] = useState<Selection>("new");
  const [notice, setNotice] = useState<string | null>(null);
  const courses = useAdminCourses();

  const select = (next: Selection) => {
    setSelection(next);
    setNotice(null);
  };

  return (
    <main className="flex-1 p-md md:p-xl flex flex-col gap-xl min-w-0">
      <div className="flex items-center justify-between">
        <h1 className="font-display text-display-md-mobile md:text-display-md text-ink">과정 관리</h1>
        <button type="button" onClick={() => select("new")} className={primaryButtonClass}>
          과정 등록
        </button>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-xl items-start">
        {/* 1. 과정 목록 */}
        <section className="lg:col-span-7 bg-surface-1 border border-hairline rounded-xl overflow-x-auto">
          {courses.isPending ? (
            <LoadingState label="과정 목록을 불러오는 중이에요." />
          ) : courses.isError ? (
            <ErrorState error={courses.error} onRetry={() => courses.refetch()} />
          ) : (
            <table className="w-full text-left border-collapse whitespace-nowrap">
              <thead>
                <tr className="border-b border-hairline bg-canvas">
                  <th className="px-lg py-sm font-caption text-caption text-ink-muted">분야</th>
                  <th className="px-lg py-sm font-caption text-caption text-ink-muted">과정명</th>
                  <th className="px-lg py-sm font-caption text-caption text-ink-muted">공개</th>
                  <th className="px-lg py-sm font-caption text-caption text-ink-muted">기수 수</th>
                  <th className="px-lg py-sm font-caption text-caption text-ink-muted text-right">관리</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-hairline-soft">
                {courses.data.map((course) => (
                  <tr key={course.id} className={selection === course.id ? "bg-canvas" : undefined}>
                    <td className="px-lg py-md font-body text-body-sm text-ink-muted">{CATEGORY_LABEL[course.category]}</td>
                    <td className="px-lg py-md font-body text-body-sm text-ink">{course.title}</td>
                    <td className={`px-lg py-md font-body text-body-sm ${course.isPublic ? "text-ink" : "text-ink-muted"}`}>
                      {course.isPublic ? "공개" : "비공개"}
                    </td>
                    <td className="px-lg py-md font-body text-body-sm text-ink tabular-nums">{course.cohortCount}</td>
                    <td className="px-lg py-md text-right">
                      <button type="button" onClick={() => select(course.id)} className="font-caption text-caption text-ink underline whitespace-nowrap">
                        수정
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>

        {/* 2. 과정 등록·수정 폼 */}
        <section className="lg:col-span-5 bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-md">
          <h2 className="font-card text-card-title text-ink">{selection === "new" ? "과정 등록" : "과정 수정"}</h2>
          {selection === "new" ? (
            <CourseForm
              key="new"
              courseId={null}
              initial={EMPTY_COURSE}
              notice={notice}
              onSaved={(saved) => {
                // 등록이 끝나면 방금 만든 과정의 수정 화면으로 바꾼다.
                setSelection(saved.id);
                setNotice("과정을 등록했어요.");
              }}
              onCancel={() => select("new")}
            />
          ) : (
            <EditCourse
              courseId={selection}
              notice={notice}
              onSaved={() => setNotice("저장했어요.")}
              onCancel={() => select("new")}
            />
          )}
        </section>
      </div>
    </main>
  );
}

/** 수정할 과정의 최신 내용을 받아 와서 폼을 채운다. */
function EditCourse({ courseId, notice, onSaved, onCancel }: { courseId: number; notice: string | null; onSaved: () => void; onCancel: () => void }) {
  const course = useAdminCourse(courseId);
  if (course.isPending) return <LoadingState label="과정 내용을 불러오는 중이에요." />;
  if (course.isError) return <ErrorState error={course.error} onRetry={() => course.refetch()} />;

  const { id: _id, ...initial } = course.data;
  // key: 다른 과정을 고르면 폼을 새로 시작한다
  return <CourseForm key={courseId} courseId={courseId} initial={initial} notice={notice} onSaved={onSaved} onCancel={onCancel} />;
}

function CourseForm({
  courseId,
  initial,
  notice,
  onSaved,
  onCancel,
}: {
  courseId: number | null;
  initial: CourseInput;
  notice: string | null;
  onSaved: (saved: AdminCourse) => void;
  onCancel: () => void;
}) {
  const [form, setForm] = useState<CourseInput>(initial);
  // 사용 도구는 쉼표로 구분한 한 줄로 입력받는다 ("Java, Spring Boot")
  const [toolsText, setToolsText] = useState(initial.tools.join(", "));
  const save = useSaveCourse();

  const set = <K extends keyof CourseInput>(key: K, value: CourseInput[K]) => setForm((prev) => ({ ...prev, [key]: value }));

  const submit = (e: FormEvent) => {
    e.preventDefault();
    const tools = toolsText.split(",").map((t) => t.trim()).filter((t) => t !== "");
    save.mutate({ courseId, input: { ...form, tools } }, { onSuccess: onSaved });
  };

  return (
    <form onSubmit={submit} className="flex flex-col gap-md" noValidate>
      <Field id="course-title" label="과정명" required>
        <input id="course-title" type="text" value={form.title} onChange={(e) => set("title", e.target.value)} className={inputClass} />
      </Field>
      <Field id="course-category" label="분야" required>
        <select
          id="course-category"
          value={form.category}
          onChange={(e) => set("category", e.target.value as CourseInput["category"])}
          className={inputClass}
        >
          {CATEGORIES.map((c) => (
            <option key={c} value={c}>
              {CATEGORY_LABEL[c]}
            </option>
          ))}
        </select>
      </Field>
      <Field id="course-summary" label="한 줄 소개 (목록 카드)" required>
        <input id="course-summary" type="text" value={form.summary} onChange={(e) => set("summary", e.target.value)} className={inputClass} />
      </Field>
      <Field id="course-lead" label="상단 소개 (상세 제목 아래)" required>
        <textarea id="course-lead" rows={2} value={form.lead} onChange={(e) => set("lead", e.target.value)} className={textareaClass} />
      </Field>
      <Field id="course-description" label="과정 소개" required>
        <textarea id="course-description" rows={4} value={form.description} onChange={(e) => set("description", e.target.value)} className={textareaClass} />
      </Field>

      <RowsEditor
        idPrefix="highlight"
        label="핵심 수치"
        rows={form.highlights}
        fields={[
          { key: "label", label: "이름 (예: 실습 중심 커리큘럼)" },
          { key: "value", label: "값 (예: 640시간)" },
        ]}
        emptyRow={{ label: "", value: "" }}
        maxRows={6}
        onChange={(rows) => set("highlights", rows)}
      />

      <Field id="course-tools" label="사용 도구 (쉼표로 구분)">
        <input id="course-tools" type="text" value={toolsText} onChange={(e) => setToolsText(e.target.value)} placeholder="Java 21, Spring Boot, MySQL" className={inputClass} />
      </Field>

      <RowsEditor
        idPrefix="curriculum"
        label="커리큘럼"
        rows={form.curriculum}
        fields={[
          { key: "period", label: "기간 (예: 1~2개월차)" },
          { key: "title", label: "제목" },
          { key: "description", label: "설명", multiline: true },
        ]}
        emptyRow={{ period: "", title: "", description: "" }}
        maxRows={12}
        onChange={(rows) => set("curriculum", rows)}
      />

      <Field id="course-target" label="지원 대상" required>
        <textarea id="course-target" rows={3} value={form.targetAudience} onChange={(e) => set("targetAudience", e.target.value)} className={textareaClass} />
      </Field>

      <RowsEditor
        idPrefix="faq"
        label="FAQ"
        rows={form.faq}
        fields={[
          { key: "question", label: "질문" },
          { key: "answer", label: "답변", multiline: true },
        ]}
        emptyRow={{ question: "", answer: "" }}
        maxRows={20}
        onChange={(rows) => set("faq", rows)}
      />

      <label className="flex items-center gap-sm cursor-pointer">
        <input
          type="checkbox"
          checked={form.isPublic}
          onChange={(e) => set("isPublic", e.target.checked)}
          className="rounded-xs border-hairline text-primary focus:ring-primary"
        />
        <span className="font-body text-body-sm text-ink">과정 공개 (끄면 사용자 화면에서 숨겨져요)</span>
      </label>

      <FormMessage error={save.isError ? errorMessage(save.error) : null} success={save.isPending ? null : notice} />

      <div className="flex items-center gap-sm pt-sm border-t border-hairline-soft">
        <button type="submit" disabled={save.isPending} className={`flex-1 ${primaryButtonClass}`}>
          {save.isPending ? "저장하는 중…" : "저장"}
        </button>
        <button type="button" onClick={onCancel} className={secondaryButtonClass}>
          취소
        </button>
      </div>
    </form>
  );
}
