// 메인 하단 자주 묻는 질문 (질문을 누르면 답변이 펼쳐지는 아코디언)
// 답변 내용은 과정 상세(지원 대상·선발 절차), REQUIREMENTS(결제 기한 72시간, 기수별 국비/자비)와 맞춘다.
// 정부 지원 제도(내일배움카드, 훈련장려금 등)는 기준이 바뀔 수 있어 확인처를 함께 안내한다.

type Faq = { q: string; a: string };
type FaqGroup = { title: string; items: Faq[] };

const CUSTOMER_CENTER = { tel: "010-8432-2077", hours: "평일 10:00 ~ 18:00" };

const FAQ_GROUPS: FaqGroup[] = [
  {
    title: "지원·선발",
    items: [
      {
        q: "비전공자도 지원할 수 있나요?",
        a: "네, 전공과 관계없이 지원할 수 있습니다. 다만 백엔드·프론트엔드 과정은 기초 프로그래밍 문법을 이해하고 있어야 수업을 따라오기 수월합니다. 서류 심사에서는 전공보다 학습 의지와 사전 학습 경험을 중요하게 봅니다.",
      },
      {
        q: "지원자격은 어떻게 되나요?",
        a: "평일 09:00 ~ 19:00 풀타임으로 6개월 동안 수업에 참여할 수 있는 분이라면 누구나 지원할 수 있습니다. 과정별 세부 지원 대상은 각 과정 상세 페이지의 '지원 대상 및 선발 절차'에서 확인해 주세요. 국비지원 기수는 국민내일배움카드 발급 요건도 충족해야 합니다.",
      },
      {
        q: "지금 모집 중인 과정이 없으면 어떻게 하나요?",
        a: "과정 페이지에서 '모집예정' 기수의 개강일을 확인할 수 있습니다. 모집 시작 알림 기능은 준비 중이며, 그 전까지는 고객센터로 문의하시면 다음 기수 일정을 안내해 드립니다.",
      },
      {
        q: "합격하면 바로 수강이 시작되나요?",
        a: "합격 안내를 받은 뒤 72시간 이내에 결제를 마치면 수강이 확정되고, 수업은 해당 기수의 개강일에 시작합니다. 기한 안에 결제하지 않으면 합격이 만료되니 마이페이지에서 결제 기한을 꼭 확인해 주세요.",
      },
      {
        q: "부트캠프 상담은 어떻게 받을 수 있나요?",
        a: `고객센터(${CUSTOMER_CENTER.tel}, ${CUSTOMER_CENTER.hours})로 연락하시면 과정 선택, 지원 절차, 국비지원 여부를 상담해 드립니다. 온라인 설명회도 준비 중입니다.`,
      },
    ],
  },
  {
    title: "수업 방식",
    items: [
      {
        q: "교육 과정은 온라인/오프라인 중 어떤 방식으로 진행되나요?",
        a: "모든 과정은 온라인 실시간으로 진행됩니다. 정해진 시간에 라이브 강의에 참여하고, 매주 현업 멘토의 코드 리뷰와 피드백을 받으며, 후반부에는 다른 직군과 함께 팀 프로젝트를 진행합니다.",
      },
      {
        q: "거주 지역 상관없이 수강할 수 있나요?",
        a: "네, 온라인 실시간 수업이라 거주 지역과 관계없이 수강할 수 있습니다. 안정적인 인터넷 환경과 노트북(웹캠·마이크 포함)만 준비해 주세요.",
      },
      {
        q: "직장 또는 학업과 병행이 가능할까요?",
        a: "평일 09:00 ~ 19:00 풀타임 실시간 수업에 과제와 팀 프로젝트가 더해지는 일정이라 병행은 어렵습니다. 국비지원 기수는 재직·재학 상태에 따라 참여가 제한될 수도 있으니 지원 전에 고객센터로 문의해 주세요.",
      },
      {
        q: "수료 후 취업 지원은 어떤 방식으로 이루어지나요?",
        a: "수료 전후로 이력서·포트폴리오 첨삭, 현업 멘토와의 모의 면접, 채용 정보 공유를 지원합니다. 팀 프로젝트 결과물은 포트폴리오로 바로 활용할 수 있도록 정리를 도와드립니다.",
      },
    ],
  },
  {
    title: "국비지원·교육비",
    items: [
      {
        q: "교육비는 전액 지원되나요?",
        a: "기수마다 다릅니다. 국비지원 기수는 정부 기준에 따라 교육비가 지원되며, 자부담금이 있으면 과정 페이지에 함께 안내합니다. 자비 기수는 과정 페이지에 표시된 수강료를 결제합니다.",
      },
      {
        q: "현재 내일배움카드가 없는데 신청이 가능할까요?",
        a: "국비지원 기수에 참여하려면 국민내일배움카드가 필요합니다. 카드는 고용24에서 신청할 수 있고 발급까지 시간이 걸릴 수 있으니, 지원과 함께 미리 신청해 두시는 것을 권장합니다. 자비 기수는 카드 없이 지원할 수 있습니다.",
      },
      {
        q: "훈련장려금은 어떻게 지급되나요?",
        a: "국비지원 기수에 한해, 고용노동부 기준에 따라 단위기간(1개월)마다 출석률 요건(80% 이상)을 충족하면 내일배움카드에 연결된 계좌로 지급됩니다. 지급 금액과 기준은 정부 지침에 따라 바뀔 수 있으니 고용24 공지를 함께 확인해 주세요.",
      },
      {
        q: "국민취업지원제도와 병행할 수 있나요?",
        a: "참여 유형과 진행 단계에 따라 병행 여부가 달라집니다. 국민취업지원제도에 참여 중이라면 담당 고용센터 상담사에게 먼저 확인한 뒤 지원해 주세요.",
      },
      {
        q: "이미 국비지원을 받은 적이 있는 경우 재참여가 가능한가요?",
        a: "이전 참여 이력과 남은 지원 한도에 따라 재참여가 제한될 수 있습니다. 고용24 또는 가까운 고용센터에서 참여 가능 여부를 확인하신 뒤 지원해 주세요. 자비 기수는 이력과 관계없이 지원할 수 있습니다.",
      },
    ],
  },
];

export default function HomeFaq() {
  return (
    <section id="faq" className="max-w-[1280px] mx-auto px-lg pb-section scroll-mt-20">
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-xl lg:gap-xxl items-start">
        {/* 왼쪽: 제목 + 고객센터 안내 (데스크톱에서는 스크롤해도 고정) */}
        <div className="lg:col-span-4 lg:sticky lg:top-24 flex flex-col gap-lg">
          <div className="flex flex-col gap-xs">
            <span className="font-eyebrow text-eyebrow text-ink-muted">FAQ</span>
            <h2 className="font-display text-display-md-mobile md:text-display-md text-ink">자주 묻는 질문</h2>
            <p className="font-body text-body text-ink-muted">
              지원부터 수업, 국비지원까지 많이 물어보시는 내용을 모았습니다. 질문을 누르면 답변이 펼쳐집니다.
            </p>
          </div>

          <div className="bg-inverse-canvas text-inverse-ink rounded-xl p-lg flex flex-col gap-md">
            <span className="material-symbols-outlined text-accent text-headline" aria-hidden="true">
              support_agent
            </span>
            <div className="flex flex-col gap-xxs">
              <p className="font-card text-card-title text-inverse-ink">원하는 답을 찾지 못하셨나요?</p>
              <p className="font-body text-body-sm text-inverse-ink-muted">
                고객센터로 문의하시면 담당 매니저가 직접 안내해 드립니다.
              </p>
            </div>
            <div className="flex flex-col gap-xxs pt-sm border-t border-inverse-ink/15">
              <span className="font-display text-headline text-inverse-ink tabular-nums">{CUSTOMER_CENTER.tel}</span>
              <span className="font-caption text-caption text-inverse-ink-muted">{CUSTOMER_CENTER.hours} (주말·공휴일 휴무)</span>
            </div>
            <a
              href={`tel:${CUSTOMER_CENTER.tel.replace(/-/g, "")}`}
              className="inline-flex items-center justify-center gap-xs bg-accent text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md transition-opacity duration-state-change hover:opacity-90 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent focus-visible:ring-offset-2 focus-visible:ring-offset-inverse-canvas"
            >
              <span className="material-symbols-outlined text-body-lg" aria-hidden="true">call</span>
              <span>고객센터 문의하기</span>
            </a>
          </div>
        </div>

        {/* 오른쪽: 주제별 질문 목록 */}
        <div className="lg:col-span-8 flex flex-col gap-xl">
          {FAQ_GROUPS.map((group) => (
            <div key={group.title} className="flex flex-col gap-sm">
              <h3 className="font-eyebrow text-eyebrow text-ink-muted">{group.title}</h3>
              <div className="bg-surface-1 border border-hairline rounded-lg divide-y divide-hairline-soft">
                {group.items.map((item) => (
                  <details key={item.q} className="group">
                    <summary className="flex items-center justify-between gap-md cursor-pointer list-none px-lg py-md rounded-lg hover:bg-canvas/60 transition-colors duration-state-change [&::-webkit-details-marker]:hidden">
                      <span className="flex items-start gap-sm">
                        <span className="font-mono text-mono text-accent pt-xxs" aria-hidden="true">Q</span>
                        <span className="font-body text-body text-ink">{item.q}</span>
                      </span>
                      <span
                        className="material-symbols-outlined text-ink-muted shrink-0 transition-transform duration-state-change group-open:rotate-180"
                        aria-hidden="true"
                      >
                        expand_more
                      </span>
                    </summary>
                    <div className="flex items-start gap-sm px-lg pb-lg">
                      <span className="font-mono text-mono text-ink-muted pt-xxs" aria-hidden="true">A</span>
                      <p className="font-body text-body-sm text-ink-muted">{item.a}</p>
                    </div>
                  </details>
                ))}
              </div>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
