import { X } from 'lucide-react'
import { useEffect } from 'react'
import { Badge } from '../ui/badge'
import { Button } from '../ui/button'

function candidateName(candidate) {
  return candidate?.candidateName || candidate?.fileName || 'Candidate'
}

function scoreLabel(score) {
  if (score == null) return 'Not screened'
  if (score >= 80) return 'Strong match'
  if (score >= 50) return 'Moderate match'
  return 'Limited match'
}

function formatDateTime(value) {
  if (!value) return 'Not screened yet'
  return new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  }).format(new Date(value))
}

function SkillList({ label, skills, emptyText }) {
  const values = Array.isArray(skills) ? skills.filter(Boolean) : []

  return (
    <section>
      <h3 className="text-xs font-semibold uppercase tracking-[0.2em] text-slate-500">{label}</h3>
      {values.length > 0 ? (
        <div className="mt-3 flex flex-wrap gap-2">
          {values.map((skill) => (
            <Badge key={skill} className="text-[10px]">{skill}</Badge>
          ))}
        </div>
      ) : (
        <p className="mt-3 text-sm text-slate-400">{emptyText}</p>
      )}
    </section>
  )
}

export function CandidateDetailsDialog({ candidate, onClose }) {
  useEffect(() => {
    if (!candidate) return undefined

    const handleKeyDown = (event) => {
      if (event.key === 'Escape') {
        onClose()
      }
    }

    document.addEventListener('keydown', handleKeyDown)
    return () => document.removeEventListener('keydown', handleKeyDown)
  }, [candidate, onClose])

  if (!candidate) {
    return null
  }

  const name = candidateName(candidate)
  const screened = candidate.status === 'SCREENED'

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/80 px-4 py-6 backdrop-blur-sm" role="presentation" onMouseDown={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="candidate-details-title"
        className="max-h-[90vh] w-full max-w-3xl overflow-y-auto rounded-[24px] border border-slate-800 bg-slate-950 p-6 shadow-2xl"
        onMouseDown={(event) => event.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.24em] text-blue-200">Candidate details</p>
            <h2 id="candidate-details-title" className="mt-2 text-2xl font-semibold text-slate-50">{name}</h2>
            {candidate.email ? <p className="mt-1 text-sm text-slate-300">{candidate.email}</p> : null}
          </div>
          <Button type="button" variant="ghost" size="icon" onClick={onClose} aria-label="Close candidate details">
            <X className="h-5 w-5" />
          </Button>
        </div>

        <div className="mt-6 grid gap-3 sm:grid-cols-3">
          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
            <p className="text-xs uppercase tracking-[0.2em] text-slate-500">Resume</p>
            <p className="mt-2 text-sm font-medium text-slate-100">{candidate.fileName || 'Resume file unavailable'}</p>
          </div>
          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
            <p className="text-xs uppercase tracking-[0.2em] text-slate-500">Score</p>
            <p className="mt-2 text-sm font-medium text-slate-100">{screened ? `${candidate.aiScore}/100` : 'Ready'}</p>
          </div>
          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
            <p className="text-xs uppercase tracking-[0.2em] text-slate-500">Status</p>
            <p className="mt-2 text-sm font-medium text-slate-100">{screened ? scoreLabel(candidate.aiScore) : 'Ready to screen'}</p>
          </div>
        </div>

        <div className="mt-6 grid gap-6 lg:grid-cols-2">
          <SkillList label="Matched skills" skills={candidate.matchedSkills} emptyText="No matched skills were returned." />
          <SkillList label="Missing skills" skills={candidate.missingSkills} emptyText="No missing skills were returned." />
        </div>

        <section className="mt-6">
          <h3 className="text-xs font-semibold uppercase tracking-[0.2em] text-slate-500">AI explanation</h3>
          <p className="mt-3 rounded-2xl border border-slate-800 bg-slate-900/70 p-4 text-sm leading-6 text-slate-200">
            {candidate.aiExplanation || 'No explanation is available for this candidate yet.'}
          </p>
        </section>

        <p className="mt-6 text-xs uppercase tracking-[0.2em] text-slate-500">Screened at: {formatDateTime(candidate.screenedAt)}</p>
      </div>
    </div>
  )
}