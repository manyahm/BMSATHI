function wrapLabel(text, width) {
  const maxChars = Math.max(8, Math.floor(width / 5))
  if (!text || text.length <= maxChars) return [text]
  const splitIdx = text.lastIndexOf(' ', maxChars)
  if (splitIdx > 0) {
    return [text.slice(0, splitIdx), text.slice(splitIdx + 1)]
  }
  return [text.slice(0, maxChars), text.slice(maxChars)]
}

export default function FloorPlan({
  floor,
  theme = 'light',
  selectedRoomId,
  highlightedIds = [],
  onSelectRoom,
}) {
  if (!floor) return null

  const highlightSet = new Set(highlightedIds)
  const rooms = floor.rooms || []
  const clipId = `fp-clip-${floor.floorKey}`

  const renderRooms = (withLabels) =>
    rooms.map((r) => {
      const isSelected = r.id === selectedRoomId
      const isHighlighted = highlightSet.has(r.id)
      const active = isSelected || isHighlighted
      const interactive = Boolean(r.interactive)
      const lines = interactive && withLabels ? wrapLabel(r.label, r.width) : []
      const cx = r.x + r.width / 2
      const cy = r.y + r.height / 2

      return (
        <g
          key={`${withLabels ? 'full' : 'shape'}-${r.id}`}
          className={[
            'fp__room',
            `fp__room--${r.type || 'class'}`,
            interactive ? 'is-interactive' : 'is-empty',
            active ? 'is-selected' : '',
          ]
            .filter(Boolean)
            .join(' ')}
          role={interactive ? 'button' : undefined}
          tabIndex={interactive ? 0 : undefined}
          aria-label={interactive ? `${r.label}, ${floor.floorName}` : undefined}
          aria-pressed={interactive ? active : undefined}
          onClick={interactive ? () => onSelectRoom?.(r) : undefined}
          onKeyDown={
            interactive
              ? (e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault()
                    onSelectRoom?.(r)
                  }
                }
              : undefined
          }
        >
          <title>{interactive ? `${r.label} (${floor.floorName})` : 'Unassigned space'}</title>
          <rect x={r.x} y={r.y} width={r.width} height={r.height} rx="3" />
          {active && (
            <rect
              className="fp__pulse-ring"
              x={r.x - 2}
              y={r.y - 2}
              width={r.width + 4}
              height={r.height + 4}
              rx="5"
            />
          )}
          {lines.map((line, li) => (
            <text
              key={li}
              className="fp__label"
              x={cx}
              y={cy + 3 + (li - (lines.length - 1) / 2) * 10}
              textAnchor="middle"
            >
              {line}
            </text>
          ))}
        </g>
      )
    })

  return (
    <div className={`fp-scroll fp-scroll--${theme}`}>
      <svg
        className={`fp fp--arch fp--${theme}`}
        viewBox={floor.viewBox || '0 0 1000 640'}
        role="img"
        aria-label={`${floor.blockName} ${floor.floorName} interactive floor plan`}
      >
        {floor.clipOutline && floor.outlinePath && (
          <defs>
            <clipPath id={clipId}>
              <path d={floor.outlinePath} />
            </clipPath>
          </defs>
        )}

        <rect className="fp__ground" x="0" y="0" width="100%" height="100%" rx="16" />

        {floor.baseRect && (
          <rect
            className="fp__shell"
            x={floor.baseRect.x}
            y={floor.baseRect.y}
            width={floor.baseRect.width}
            height={floor.baseRect.height}
            rx="10"
          />
        )}
        {floor.outlinePath && <path className="fp__shell" d={floor.outlinePath} />}

        {(floor.corridors || []).map((c, idx) => (
          <rect
            key={`corr-${idx}`}
            className="fp__corr"
            x={c.x}
            y={c.y}
            width={c.width}
            height={c.height}
            rx="3"
          />
        ))}

        {floor.clipOutline && floor.outlinePath ? (
          <>
            <g clipPath={`url(#${clipId})`}>{renderRooms(false)}</g>
            {rooms.map((r) => {
              if (!r.interactive) return null
              const isSelected = r.id === selectedRoomId || highlightSet.has(r.id)
              const lines = wrapLabel(r.label, r.width)
              const cx = r.x + r.width / 2
              const cy = r.y + r.height / 2
              return (
                <g key={`lbl-${r.id}`} className={`fp__room fp__room--${r.type || 'class'} ${isSelected ? 'is-selected' : ''}`} style={{ pointerEvents: 'none' }}>
                  {lines.map((line, li) => (
                    <text
                      key={li}
                      className="fp__label"
                      x={cx}
                      y={cy + 3 + (li - (lines.length - 1) / 2) * 10}
                      textAnchor="middle"
                    >
                      {line}
                    </text>
                  ))}
                </g>
              )
            })}
          </>
        ) : (
          renderRooms(true)
        )}

        {(floor.extraLabels || []).map((t, idx) => (
          <text key={`extra-${idx}`} className="fp__label" x={t.x} y={t.y} textAnchor="middle">
            {t.text}
          </text>
        ))}

        {(floor.stairs || []).map((s, idx) => (
          <g key={`stair-${idx}`} className="fp__stair">
            <rect x={s.x} y={s.y} width={s.width} height={s.height} rx="4" />
            <text
              className="fp__stair-label"
              x={s.x + s.width / 2}
              y={s.y + s.height / 2 + 3}
              textAnchor="middle"
            >
              {s.label || 'Stairs'}
            </text>
          </g>
        ))}
      </svg>
    </div>
  )
}
