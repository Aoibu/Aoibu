// Aoibu ⇄ Liquid Glass UI bridge.
// The components in ./components/liquid-glass are copied verbatim from
// https://github.com/bilalgursen/liquid-glass (MIT) and are never edited.
// This file only mounts them into the static site's DOM and exposes `window.LG`
// so the plain-JS pages (assets/js/*.js) can use them.
import './styles.css'

import { useEffect, useLayoutEffect, useRef, useState, type ReactNode } from 'react'
import { flushSync } from 'react-dom'
import { createRoot, type Root } from 'react-dom/client'
import { Field } from '@ui-sdk/react/field'

import { GlassActionButton, GlassBadge, GlassButton, GlassButtonGroup, GlassButtonGroupItem, GlassButtonGroupSeparator, GlassCard, GlassCounter, GlassSlideToConfirm, GlassTabs } from './components/liquid-glass'
import { Checkbox } from './components/liquid-glass/controls/Checkbox'
import { Switch } from './components/liquid-glass/controls/Switch'
import { createConfirm, GlassDialog, GlassDialogClose, GlassDialogContent, GlassDialogDescription, GlassDialogFooter, GlassDialogTitle } from './components/liquid-glass/glass-dialog'
import { GlassInput } from './components/liquid-glass/glass-input'
import { GlassSelect } from './components/liquid-glass/glass-select'
import { GlassToaster, toast } from './components/liquid-glass/glass-toast'

/* ------------------------------------------------------------------ Arabic on the engine's canvases
   The engine draws labels (the tabs' lens, the badge, what clear glass bends) on canvases that are not
   in the page, so they draw left-to-right and Arabic comes out in the wrong order (brackets turned,
   words swapped). Text with Arabic letters is drawn right-to-left instead. The anchor stays where the
   engine put it (left / center / right are physical), so nothing moves. The library files are untouched. */
const ARABIC = /[\u0590-\u08FF\uFB1D-\uFDFF\uFE70-\uFEFF]/
function rightToLeft(proto: Record<string, unknown> | undefined) {
  if (!proto) return
  for (const name of ['fillText', 'strokeText', 'measureText']) {
    const original = proto[name] as ((this: CanvasRenderingContext2D, text: string, ...rest: unknown[]) => unknown) | undefined
    if (typeof original !== 'function') continue
    proto[name] = function (this: CanvasRenderingContext2D, text: string, ...rest: unknown[]) {
      if (this.direction === 'rtl' || this.textAlign === 'start' || this.textAlign === 'end' || !ARABIC.test(String(text))) return original.call(this, text, ...rest)
      const was = this.direction
      this.direction = 'rtl'
      try {
        return original.call(this, text, ...rest)
      } finally {
        this.direction = was
      }
    }
  }
}
rightToLeft(window.CanvasRenderingContext2D?.prototype as unknown as Record<string, unknown>)
rightToLeft((window as unknown as { OffscreenCanvasRenderingContext2D?: { prototype: Record<string, unknown> } }).OffscreenCanvasRenderingContext2D?.prototype)

type Html = string | undefined
type Size = 'sm' | 'md' | 'lg'

/** Arabic must keep its letters joined. The library animates a label that is plain text letter by
 *  letter (each letter its own element, which breaks Arabic joining and order), and a label that is
 *  an element as one word. So the site always hands it an element. */
const Word = ({ children }: { children?: ReactNode }) => (children == null || children === '' ? null : <span className="lg-word" dir="auto">{children}</span>)

/** One of the site's own inline SVG icons, as a React node. */
const Icon = ({ html }: { html: Html }) => (html ? <span className="contents" dangerouslySetInnerHTML={{ __html: html }} /> : null)
const icon = (html: Html) => (html ? <Icon html={html} /> : undefined)

/* ------------------------------------------------------------------ mounting */
type Handle<P> = { update: (next: Partial<P>) => void; props: () => P; unmount: () => void }
const roots = new WeakMap<Element, { root: Root; unmount: () => void }>()

function mount<P>(host: Element, render: (p: P) => ReactNode, initial: P): Handle<P> {
  roots.get(host)?.unmount()
  host.replaceChildren() // the plain fallback the page drew until the glass was ready
  let props = initial
  const root = createRoot(host)
  const draw = () => flushSync(() => root.render(render(props)))
  draw()
  const unmount = () => {
    roots.delete(host)
    root.unmount()
  }
  roots.set(host, { root, unmount })
  return { update: (next) => ((props = { ...props, ...next }), draw()), props: () => props, unmount }
}

/* ------------------------------------------------------------------ button */
type ButtonProps = {
  label?: string
  href?: string
  target?: string
  onClick?: (e: MouseEvent) => unknown
  material?: 'clear' | 'tinted'
  size?: 'sm' | 'md' | 'lg' | 'xl'
  icon?: Html
  iconPosition?: 'start' | 'end'
  tint?: number
  className?: string
  ariaLabel?: string
  disabled?: boolean
  title?: string
}
function button(host: Element, p: ButtonProps) {
  return mount<ButtonProps>(
    host,
    (q) => {
      const common = {
        material: q.material,
        size: q.size,
        icon: icon(q.icon),
        iconPosition: q.iconPosition,
        tint: q.tint,
        className: q.className,
      }
      if (q.href && !q.disabled)
        return (
          <GlassButton asChild {...common}>
            <a href={q.href} target={q.target} rel={q.target ? 'noopener' : undefined} aria-label={q.ariaLabel} title={q.title} onClick={q.onClick as never}>
              <Word>{q.label}</Word>
            </a>
          </GlassButton>
        )
      return (
        <GlassButton {...common} type="button" aria-label={q.ariaLabel} title={q.title} disabled={q.disabled} onClick={q.onClick as never}>
          <Word>{q.label}</Word>
        </GlassButton>
      )
    },
    p,
  )
}

/* ------------------------------------------------------------------ tabs (segmented control) */
type TabsProps = {
  options: { value: string; label: string; count?: number | string; icon?: Html; ariaLabel?: string }[]
  value: string | null
  ariaLabel: string
  size?: Size
  onChange?: (value: string) => void
  highlightClassName?: string
}
function TabsIsland({ p }: { p: TabsProps }) {
  const [value, setValue] = useState<string | null>(p.value)
  useEffect(() => setValue(p.value), [p.value])
  return (
    <GlassTabs
      aria-label={p.ariaLabel}
      size={p.size}
      highlightClassName={p.highlightClassName}
      value={value}
      onValueChange={(v: string) => {
        setValue(v)
        p.onChange?.(v)
      }}
      options={p.options.map((o) => ({
        value: o.value,
        'aria-label': o.ariaLabel,
        icon: icon(o.icon),
        label:
          o.count == null ? (
            o.label
          ) : (
            <span className="lg-tab-label">
              {o.label}
              <span className="lg-tab-count">{o.count}</span>
            </span>
          ),
      }))}
    />
  )
}
const tabs = (host: Element, p: TabsProps) => mount<TabsProps>(host, (q) => <TabsIsland p={q} />, p)

/* ------------------------------------------------------------------ button group (toolbar / nav) */
type GroupItem = { label?: string; icon?: Html; reveal?: string; ariaLabel?: string; href?: string; target?: string; onClick?: (e: MouseEvent) => unknown; current?: boolean; className?: string; disabled?: boolean; separatorBefore?: boolean; pressed?: boolean }
type GroupProps = { ariaLabel: string; items: GroupItem[]; size?: Size; material?: 'tinted' | 'clear'; tint?: number; className?: string; orientation?: 'horizontal' | 'vertical' }
function group(host: Element, p: GroupProps) {
  return mount<GroupProps>(
    host,
    (q) => (
      <GlassButtonGroup aria-label={q.ariaLabel} size={q.size} material={q.material} tint={q.tint} className={q.className} orientation={q.orientation}>
        {q.items.flatMap((it, i) => {
          const body = (
            <>
              {icon(it.icon)}
              {it.label ? <span className="lg-item-label">{it.label}</span> : null}
            </>
          )
          const node = it.href ? (
            <GlassButtonGroupItem key={i} asChild className={it.className}>
              <a href={it.href} target={it.target} aria-label={it.ariaLabel} aria-current={it.current ? 'page' : undefined} onClick={it.onClick as never}>
                {body}
              </a>
            </GlassButtonGroupItem>
          ) : (
            <GlassButtonGroupItem
              key={i}
              className={it.className}
              reveal={it.reveal}
              aria-label={it.ariaLabel}
              aria-pressed={it.pressed}
              disabled={it.disabled}
              onClick={it.onClick as never}
            >
              {body}
            </GlassButtonGroupItem>
          )
          return it.separatorBefore ? [<GlassButtonGroupSeparator key={`s${i}`} />, node] : [node]
        })}
      </GlassButtonGroup>
    ),
    p,
  )
}

/* ------------------------------------------------------------------ action button */
type ActionProps = {
  label: string
  pendingLabel?: string
  successLabel?: string
  errorLabel?: string
  onAction: () => unknown
  onError?: (e: unknown) => void
  material?: 'clear' | 'tinted'
  size?: Size
  className?: string
  resetAfter?: number
  resetKey?: unknown
  disabled?: boolean
  sweep?: boolean | { change?: () => unknown; colors?: string[] | null }
}
const action = (host: Element, p: ActionProps) =>
  mount<ActionProps>(
    host,
    (q) => (
      // Built left-to-right (its droplet is pinned to the right end): a left-to-right frame, Arabic words inside.
      <div dir="ltr" className="contents">
      <GlassActionButton
        material={q.material}
        size={q.size}
        className={q.className}
        pendingLabel={q.pendingLabel ? <Word>{q.pendingLabel}</Word> : undefined}
        successLabel={q.successLabel ? <Word>{q.successLabel}</Word> : undefined}
        errorLabel={q.errorLabel ? <Word>{q.errorLabel}</Word> : undefined}
        resetAfter={q.resetAfter}
        resetKey={q.resetKey}
        disabled={q.disabled}
        sweep={q.sweep as never}
        onAction={q.onAction}
        onActionError={q.onError}
      >
        <Word>{q.label}</Word>
      </GlassActionButton>
      </div>
    ),
    p,
  )

/* ------------------------------------------------------------------ badge */
type BadgeProps = { text: string; className?: string; speed?: number; tint?: number }
const badge = (host: Element, p: BadgeProps) => mount<BadgeProps>(host, (q) => <GlassBadge className={q.className} speed={q.speed} tint={q.tint}>{q.text}</GlassBadge>, p)

/* ------------------------------------------------------------------ switch / checkbox */
type SwitchProps = { checked: boolean; label?: string; description?: string; size?: Size; color?: string; labelSide?: 'left' | 'right'; onChange?: (v: boolean) => void; name?: string }
function SwitchIsland({ p }: { p: SwitchProps }) {
  const [on, setOn] = useState(p.checked)
  useEffect(() => setOn(p.checked), [p.checked])
  return <Switch checked={on} label={p.label ?? ''} description={p.description} size={p.size} color={p.color} labelSide={p.labelSide} name={p.name} onChange={(v: boolean) => (setOn(v), p.onChange?.(v))} />
}
const toggle = (host: Element, p: SwitchProps) => mount<SwitchProps>(host, (q) => <SwitchIsland p={q} />, p)

type CheckProps = { checked: boolean; label?: string; size?: Size; onChange?: (v: boolean) => void }
function CheckIsland({ p }: { p: CheckProps }) {
  const [on, setOn] = useState(p.checked)
  useEffect(() => setOn(p.checked), [p.checked])
  return <Checkbox checked={on} label={p.label ?? ''} size={p.size} onChange={(v: boolean) => (setOn(v), p.onChange?.(v))} />
}
const checkbox = (host: Element, p: CheckProps) => mount<CheckProps>(host, (q) => <CheckIsland p={q} />, p)

/* ------------------------------------------------------------------ select */
type SelectProps = { label: string; options: { value: string; label: string; disabled?: boolean }[]; value: string | null; placeholder?: string; className?: string; onChange?: (v: string) => void }
function SelectIsland({ p }: { p: SelectProps }) {
  const [value, setValue] = useState<string | null>(p.value)
  useEffect(() => setValue(p.value), [p.value])
  return (
    <GlassSelect
      label={p.label}
      placeholder={p.placeholder}
      className={p.className}
      value={value}
      options={p.options}
      onValueChange={(v: string | null) => {
        setValue(v)
        if (v != null) p.onChange?.(v)
      }}
    />
  )
}
const select = (host: Element, p: SelectProps) => mount<SelectProps>(host, (q) => <SelectIsland p={q} />, p)

/* ------------------------------------------------------------------ input */
type InputProps = { value?: string; placeholder?: string; ariaLabel?: string; size?: Size; clearLabel?: string; start?: Html; type?: string; inputMode?: string; name?: string; className?: string; onChange?: (v: string) => void; onEnter?: (v: string) => void; dir?: string }
function InputIsland({ p }: { p: InputProps }) {
  const [value, setValue] = useState(p.value ?? '')
  useEffect(() => setValue(p.value ?? ''), [p.value])
  return (
    // The field is built left-to-right (its clear droplet is pinned to the right end), so it gets a
    // left-to-right frame; the text inside stays Arabic and right-aligned.
    <div dir="ltr" className="contents">
    <Field name={p.name}>
      <GlassInput
        dir={p.dir ?? 'rtl'}
        className={p.className ?? 'w-full'}
        size={p.size}
        clearLabel={p.clearLabel ?? 'مسح'}
        start={icon(p.start)}
        placeholder={p.placeholder}
        aria-label={p.ariaLabel}
        type={p.type}
        inputMode={p.inputMode as never}
        autoComplete="off"
        value={value}
        onValueChange={(v: string) => {
          setValue(v)
          p.onChange?.(v)
        }}
        onKeyDown={(e: KeyboardEvent & { currentTarget: HTMLInputElement }) => {
          if (e.key === 'Enter') p.onEnter?.(e.currentTarget.value)
        }}
      />
    </Field>
    </div>
  )
}
const input = (host: Element, p: InputProps) => mount<InputProps>(host, (q) => <InputIsland p={q} />, p)

/* ------------------------------------------------------------------ card (the page's own content on glass) */
/** The page's own elements, moved into a React tree once and left alone (their listeners and any
 *  glass islands inside them keep working). */
function Slot({ nodes }: { nodes: Node[] }) {
  const ref = useRef<HTMLSpanElement>(null)
  useLayoutEffect(() => {
    const el = ref.current
    if (el) for (const n of nodes) if (n.parentNode !== el) el.appendChild(n)
  }, [nodes])
  return <span ref={ref} className="contents" />
}
type CardProps = { className?: string; material?: 'clear' | 'tinted'; tint?: number; blur?: number; live?: boolean }
function card(host: Element, p: CardProps) {
  const nodes = Array.from(host.childNodes) // what the page drew inside the host becomes the card's content
  return mount<CardProps>(
    host,
    (q) => (
      <GlassCard material={q.material} tint={q.tint} blur={q.blur} live={q.live} className={q.className}>
        <Slot nodes={nodes} />
      </GlassCard>
    ),
    p,
  )
}

/* ------------------------------------------------------------------ counter (rolling digits) */
type CounterProps = { value: number; follow?: boolean; minDigits?: number; className?: string }
const counter = (host: Element, p: CounterProps) =>
  mount<CounterProps>(
    host,
    (q) => (
      // Digits always read left-to-right, also inside Arabic text.
      <span dir="ltr" className="lg-counter">
        <GlassCounter value={q.value} follow={q.follow} locales="en-US" format={q.minDigits ? { minimumIntegerDigits: q.minDigits, useGrouping: false } : undefined} className={q.className} />
      </span>
    ),
    p,
  )

/* ------------------------------------------------------------------ slide to confirm */
type SlideProps = {
  label: string
  pendingLabel?: string
  successLabel?: string
  errorLabel?: string
  onConfirm: () => unknown
  onError?: (e: unknown) => void
  size?: 'sm' | 'md' | 'lg' | 'xl'
  fillClassName?: string
  resetAfter?: number
  hint?: boolean
  disabled?: boolean
  className?: string
}
const slide = (host: Element, p: SlideProps) =>
  mount<SlideProps>(
    host,
    (q) => (
      // The track is built left-to-right (the thumb starts on the left), so it gets a left-to-right frame.
      <div dir="ltr" className="contents">
        <GlassSlideToConfirm
          size={q.size}
          fillClassName={q.fillClassName}
          pendingLabel={q.pendingLabel}
          successLabel={q.successLabel}
          errorLabel={q.errorLabel}
          resetAfter={q.resetAfter}
          hint={q.hint}
          disabled={q.disabled}
          className={q.className}
          onConfirm={q.onConfirm}
          onConfirmError={q.onError}
        >
          {q.label}
        </GlassSlideToConfirm>
      </div>
    ),
    p,
  )

/* ------------------------------------------------------------------ toaster + confirm (one each, on the page) */
type ConfirmText = { title: string; description?: string; confirmLabel: string; cancelLabel?: string; destructive?: boolean }
const ask = createConfirm()
let setConfirmText: ((t: ConfirmText) => void) | null = null
function Overlays({ side, align }: { side: 'top' | 'bottom'; align: 'start' | 'center' | 'end' }) {
  const [t, setT] = useState<ConfirmText>({ title: '', confirmLabel: '' })
  setConfirmText = setT
  return (
    <>
      <GlassToaster side={side} align={align} title="الإشعارات" labels={{ less: 'عرض أقل', clear: 'مسح الكل' }} />
      <GlassDialog alert controller={ask.controller}>
        <GlassDialogContent>
          <GlassDialogTitle>{t.title}</GlassDialogTitle>
          {t.description ? <GlassDialogDescription>{t.description}</GlassDialogDescription> : null}
          <GlassDialogFooter>
            <GlassDialogClose>{t.cancelLabel ?? 'إلغاء'}</GlassDialogClose>
            <GlassDialogClose variant={t.destructive ? 'destructive' : 'solid'} value="confirm">
              {t.confirmLabel}
            </GlassDialogClose>
          </GlassDialogFooter>
        </GlassDialogContent>
      </GlassDialog>
    </>
  )
}
let overlaysHost: HTMLElement | null = null
function overlays() {
  if (overlaysHost) return
  overlaysHost = document.createElement('div')
  overlaysHost.className = 'lg-overlays'
  document.body.appendChild(overlaysHost)
  const narrow = matchMedia('(max-width: 860px)').matches
  mount(overlaysHost, () => <Overlays side={narrow ? 'top' : 'bottom'} align={narrow ? 'center' : 'end'} />, {})
}
async function confirm(t: ConfirmText): Promise<boolean> {
  overlays()
  flushSync(() => setConfirmText?.(t))
  return ask()
}
function notify(message: string, opts?: Record<string, unknown>) {
  overlays()
  return toast(message, opts as never)
}
;(['success', 'info', 'warning', 'error', 'loading'] as const).forEach((k) => {
  ;(notify as unknown as Record<string, unknown>)[k] = (message: string, opts?: Record<string, unknown>) => (overlays(), (toast[k] as (m: string, o?: unknown) => unknown)(message, opts))
})
;(notify as unknown as Record<string, unknown>).promise = (p: Promise<unknown>, msgs: unknown) => (overlays(), toast.promise(p, msgs as never))
;(notify as unknown as Record<string, unknown>).dismiss = (id?: string) => toast.dismiss(id as never)

/* ------------------------------------------------------------------ public API */
const LG = { version: '2', button, tabs, group, action, badge, toggle, checkbox, select, input, card, counter, slide, toast: notify, confirm, unmount: (host: Element) => roots.get(host)?.unmount() }
declare global {
  interface Window {
    LG: typeof LG
  }
}
window.LG = LG
document.documentElement.classList.add('lg-ready')
window.dispatchEvent(new Event('lg:ready'))
