/** Decorative lens schematic: no product specifications or operational metrics. */
export function OpticalVisual() {
  return (
    <svg viewBox="0 0 640 200" className="h-[180px] w-full text-highlight xl:h-[200px]" fill="none" aria-hidden="true" focusable="false">
      <path d="M35 100H605M320 22V178" stroke="currentColor" strokeOpacity=".1" strokeDasharray="4 6" />
      <ellipse cx="320" cy="172" rx="150" ry="9" fill="currentColor" fillOpacity=".04" />
      <g stroke="currentColor">
        <ellipse cx="280" cy="100" rx="69" ry="76" fill="var(--background)" fillOpacity=".04" strokeOpacity=".45" />
        <ellipse cx="292" cy="100" rx="69" ry="76" strokeOpacity=".2" />
        <path d="M280 24H292M280 176H292" strokeOpacity=".35" />
        <ellipse cx="367" cy="100" rx="57" ry="64" fill="var(--background)" fillOpacity=".06" strokeOpacity=".55" />
        <ellipse cx="377" cy="100" rx="57" ry="64" strokeOpacity=".2" />
        <path d="M367 36H377M367 164H377" strokeOpacity=".35" />
        <path d="M239 70C244 52 257 43 274 40M333 80C338 63 348 55 361 52" strokeOpacity=".35" strokeWidth="2" strokeLinecap="round" />
        <path d="M70 67H174L280 100L367 100L474 133H570M70 133H174L280 100L367 100L474 67H570" strokeOpacity=".7" />
        <path d="M70 100H570" strokeOpacity=".45" />
        <circle cx="280" cy="100" r="4" fill="currentColor" stroke="none" />
        <circle cx="367" cy="100" r="4" fill="currentColor" stroke="none" />
        <path d="M54 61V73M48 67H60M580 127V139M574 133H586" strokeOpacity=".45" />
      </g>
    </svg>
  )
}
