import { useState, type FormEvent } from "react";
import type { AdminCoupon, CouponInput, CouponStatus, DiscountType } from "../../api/admin";
import { errorMessage } from "../../api/client";
import { Field, FormMessage, inputClass, primaryButtonClass } from "../../components/AdminForm";
import { ErrorState, LoadingState } from "../../components/QueryState";
import { useAdminCoupons, useCreateCoupon, useDeactivateCoupon } from "../../hooks/useAdmin";
import { formatDateTime, formatPrice } from "../../utils/course";

// A-06 쿠폰 관리 (FR-EXT-03). Stitch 시안이 없어 A-03 기수 관리와 같은 모양(왼쪽 목록 + 오른쪽 등록 폼)으로 만들었다.
// 이미 쓰인 쿠폰의 할인 값이 바뀌면 헷갈리므로 수정은 없고, 사용 중지만 할 수 있다 (2026-12-07 결정).

const STATUS_LABEL: Record<CouponStatus, string> = {
  SCHEDULED: "사용 전",
  ACTIVE: "사용 중",
  SOLD_OUT: "소진",
  EXPIRED: "기간 만료",
  STOPPED: "사용 중지",
};

const discountLabel = (c: Pick<AdminCoupon, "discountType" | "discountValue">) =>
  c.discountType === "RATE" ? `${c.discountValue}%` : formatPrice(c.discountValue);

/** 폼 입력값. 입력칸은 글자로 다루고 저장할 때 숫자·시각으로 바꾼다. */
type CouponForm = {
  code: string;
  name: string;
  discountType: DiscountType;
  discountValue: string;
  validFrom: string;
  validUntil: string;
  totalQuantity: string;
};

const EMPTY_FORM: CouponForm = {
  code: "",
  name: "",
  discountType: "RATE",
  discountValue: "",
  validFrom: "",
  validUntil: "",
  totalQuantity: "100",
};

/** 빈 칸은 백엔드가 "입력해 주세요"로 알려 주도록 null로 보낸다. */
const toNumber = (value: string) => (value.trim() === "" ? null : Number(value.replace(/,/g, "")));

/** 사용 기간은 시작일 00:00:00부터 마감일 23:59:59까지 (서울 시각) */
const toInput = (f: CouponForm) =>
  ({
    code: f.code.trim().toUpperCase(),
    name: f.name,
    discountType: f.discountType,
    discountValue: toNumber(f.discountValue),
    validFrom: f.validFrom ? `${f.validFrom}T00:00:00` : null,
    validUntil: f.validUntil ? `${f.validUntil}T23:59:59` : null,
    totalQuantity: toNumber(f.totalQuantity),
  }) as CouponInput;

export default function AdminCouponsPage() {
  const coupons = useAdminCoupons();
  const deactivate = useDeactivateCoupon();

  const stop = (coupon: AdminCoupon) => {
    const ok = window.confirm(
      `${coupon.code} 쿠폰을 사용 중지할까요? 이미 이 쿠폰으로 결제한 건은 그대로이고, 되돌릴 수 없어요.`,
    );
    if (ok) deactivate.mutate(coupon.id);
  };

  return (
    <main className="flex-1 p-md md:p-xl flex flex-col gap-xl min-w-0">
      <h1 className="font-display text-display-md-mobile md:text-display-md text-ink">쿠폰 관리</h1>

      {deactivate.isError && <FormMessage error={errorMessage(deactivate.error)} />}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-xl items-start">
        {/* 1. 쿠폰 목록 */}
        <section className="lg:col-span-7 bg-surface-1 border border-hairline rounded-xl overflow-x-auto">
          {coupons.isPending ? (
            <LoadingState label="쿠폰 목록을 불러오는 중이에요." />
          ) : coupons.isError ? (
            <ErrorState error={coupons.error} onRetry={() => coupons.refetch()} />
          ) : coupons.data.length === 0 ? (
            <p className="font-body text-body-sm text-ink-muted p-lg text-center">등록한 쿠폰이 없어요.</p>
          ) : (
            <table className="w-full text-left border-collapse whitespace-nowrap">
              <thead>
                <tr className="border-b border-hairline bg-canvas">
                  <th className="px-md py-sm font-caption text-caption text-ink-muted">코드·이름</th>
                  <th className="px-md py-sm font-caption text-caption text-ink-muted">할인</th>
                  <th className="px-md py-sm font-caption text-caption text-ink-muted">사용 기간</th>
                  <th className="px-md py-sm font-caption text-caption text-ink-muted">사용/수량</th>
                  <th className="px-md py-sm font-caption text-caption text-ink-muted">상태</th>
                  <th className="px-md py-sm font-caption text-caption text-ink-muted text-right">관리</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-hairline-soft">
                {coupons.data.map((c) => (
                  <tr key={c.id}>
                    <td className="px-md py-md">
                      <span className="block font-button text-button text-ink">{c.code}</span>
                      <span className="block font-caption text-caption text-ink-muted">{c.name}</span>
                    </td>
                    <td className="px-md py-md font-body text-body-sm text-ink tabular-nums">{discountLabel(c)}</td>
                    <td className="px-md py-md font-caption text-caption text-ink-muted tabular-nums">
                      {formatDateTime(c.validFrom)}
                      <br />~ {formatDateTime(c.validUntil)}
                    </td>
                    <td className="px-md py-md font-body text-body-sm text-ink tabular-nums">
                      {c.usedCount} / {c.totalQuantity}
                    </td>
                    <td className={`px-md py-md font-caption text-caption ${c.status === "ACTIVE" ? "text-ink" : "text-ink-muted"}`}>
                      {STATUS_LABEL[c.status]}
                    </td>
                    <td className="px-md py-md text-right">
                      {c.status !== "STOPPED" && (
                        <button
                          type="button"
                          onClick={() => stop(c)}
                          disabled={deactivate.isPending}
                          className="font-caption text-caption text-ink-muted hover:text-ink underline whitespace-nowrap disabled:opacity-50"
                        >
                          사용 중지
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>

        {/* 2. 쿠폰 등록 폼 */}
        <section className="lg:col-span-5 bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-md">
          <h2 className="font-card text-card-title text-ink">쿠폰 등록</h2>
          <CouponFormView />
        </section>
      </div>
    </main>
  );
}

function CouponFormView() {
  const [form, setForm] = useState<CouponForm>(EMPTY_FORM);
  const [notice, setNotice] = useState<string | null>(null);
  const create = useCreateCoupon();
  const set = <K extends keyof CouponForm>(key: K, value: CouponForm[K]) => {
    setForm((prev) => ({ ...prev, [key]: value }));
    setNotice(null);
  };

  const submit = (e: FormEvent) => {
    e.preventDefault();
    create.mutate(toInput(form), {
      onSuccess: (saved) => {
        setForm(EMPTY_FORM);
        setNotice(`${saved.code} 쿠폰을 등록했어요. 회원은 결제 화면에서 이 코드를 입력해 쓸 수 있어요.`);
      },
    });
  };

  return (
    <form onSubmit={submit} className="flex flex-col gap-md" noValidate>
      <div className="grid grid-cols-2 gap-sm">
        <Field id="coupon-code" label="쿠폰 코드" required>
          <input
            id="coupon-code"
            value={form.code}
            onChange={(e) => set("code", e.target.value.toUpperCase())}
            maxLength={20}
            placeholder="WELCOME10"
            className={`${inputClass} uppercase`}
          />
        </Field>
        <Field id="coupon-quantity" label="총 수량" required>
          <input
            id="coupon-quantity"
            type="number"
            min={1}
            value={form.totalQuantity}
            onChange={(e) => set("totalQuantity", e.target.value)}
            className={`${inputClass} tabular-nums`}
          />
        </Field>
      </div>
      <p className="-mt-xs font-caption text-caption text-ink-muted">코드는 영문·숫자·-·_ 4~20자예요. 한 회원은 한 번만 쓸 수 있어요.</p>
      <Field id="coupon-name" label="쿠폰 이름" required>
        <input
          id="coupon-name"
          value={form.name}
          onChange={(e) => set("name", e.target.value)}
          maxLength={50}
          placeholder="신규 회원 10% 할인"
          className={inputClass}
        />
      </Field>
      <div className="grid grid-cols-2 gap-sm">
        <Field id="coupon-type" label="할인 방식" required>
          <select
            id="coupon-type"
            value={form.discountType}
            onChange={(e) => set("discountType", e.target.value as DiscountType)}
            className={inputClass}
          >
            <option value="RATE">정률(%)</option>
            <option value="FIXED">정액(원)</option>
          </select>
        </Field>
        <Field id="coupon-value" label={form.discountType === "RATE" ? "할인율(%)" : "할인 금액(원)"} required>
          <input
            id="coupon-value"
            type="number"
            min={1}
            value={form.discountValue}
            onChange={(e) => set("discountValue", e.target.value)}
            className={`${inputClass} tabular-nums`}
          />
        </Field>
      </div>
      <div className="grid grid-cols-2 gap-sm">
        <Field id="coupon-from" label="사용 시작일" required>
          <input
            id="coupon-from"
            type="date"
            value={form.validFrom}
            onChange={(e) => set("validFrom", e.target.value)}
            className={`${inputClass} tabular-nums`}
          />
        </Field>
        <Field id="coupon-until" label="사용 마감일" required>
          <input
            id="coupon-until"
            type="date"
            value={form.validUntil}
            onChange={(e) => set("validUntil", e.target.value)}
            className={`${inputClass} tabular-nums`}
          />
        </Field>
      </div>
      <p className="-mt-xs font-caption text-caption text-ink-muted">
        시작일 00:00부터 마감일 23:59까지 쓸 수 있어요. 얼리버드 가격이 있으면 얼리버드 가격에서 할인해요.
      </p>

      <FormMessage error={create.isError ? errorMessage(create.error) : null} success={create.isPending ? null : notice} />

      <div className="pt-sm border-t border-hairline-soft">
        <button type="submit" disabled={create.isPending} className={`w-full ${primaryButtonClass}`}>
          {create.isPending ? "등록하는 중…" : "등록"}
        </button>
      </div>
    </form>
  );
}
