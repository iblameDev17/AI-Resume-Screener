import { useMemo, useState } from 'react'
import { Download, Eye } from 'lucide-react'
import { BarChart, Bar, ResponsiveContainer, Tooltip, XAxis, YAxis, PieChart, Pie, Cell } from 'recharts'
import { Badge } from '../ui/badge'
import { Button } from '../ui/button'
import { Card, CardContent } from '../ui/card'
import { CandidateDetailsDialog } from './CandidateDetailsDialog'

const SKILL_COLORS = ['#34d399', '#f97316']

function candidateName(candidate) {
  return candidate.candidateName || candidate.fileName || 'Candidate'
}

function scoreLabel(score) {
  if (score >= 80) return 'Strong'
  if (score >= 50) return 'Moderate'
  return 'Limited'
}

function csv(value) {
  return `"${String(value ?? '').replaceAll('"', '""')}"`
}

function filenameFor(jobTitle) {
  const slug = String(jobTitle || 'job')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')

  return `hireiq-${slug || 'job'}-candidate-rankings.csv`
}

export function ScreeningDashboard({ candidates, jobTitle }) {
  const [detailsCandidate, setDetailsCandidate] = useState(null)
  const screened = useMemo(() => candidates.filter((candidate) => candidate.status === 'SCREENED'), [candidates])
  const ready = candidates.length - screened.length
  const averageScore = screened.length
    ? Math.round(screened.reduce((total, candidate) => total + (candidate.aiScore || 0), 0) / screened.length)
    : null
  const skillTotals = useMemo(() => {
    const matched = screened.reduce((total, candidate) => total + (Array.isArray(candidate.matchedSkills) ? candidate.matchedSkills.length : 0), 0)
    const missing = screened.reduce((total, candidate) => total + (Array.isArray(candidate.missingSkills) ? candidate.missingSkills.length : 0), 0)

    return [
      { name: 'Matched skills', value: matched },
      { name: 'Missing skills', value: missing },
    ]
  }, [screened])
  const hasSkillTotals = skillTotals.some((item) => item.value > 0)

  const download = () => {
    const rows = [
      ['Rank', 'Candidate Name', 'Email', 'Resume File', 'Score', 'Matched Skills', 'Missing Skills', 'AI Explanation', 'Screened At'],
      ...screened.map((candidate, index) => [
        index + 1,
        candidateName(candidate),
        candidate.email,
        candidate.fileName,
        candidate.aiScore,
        (candidate.matchedSkills || []).join('; '),
        (candidate.missingSkills || []).join('; '),
        candidate.aiExplanation,
        candidate.screenedAt,
      ]),
    ]
    const blob = new Blob([rows.map((row) => row.map(csv).join(',')).join('\n')], { type: 'text/csv' })
    const href = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = href
    link.download = filenameFor(jobTitle)
    link.click()
    URL.revokeObjectURL(href)
  }

  return (
    <section className="space-y-6">
      <Card>
        <CardContent>
          <div className="flex flex-wrap justify-between gap-4">
            <div>
              <h2 className="text-xl font-semibold text-slate-50">Candidate rankings</h2>
              <p className="mt-1 text-sm text-slate-300">Saved results are ordered by fit for this role.</p>
            </div>
            <Button variant="secondary" disabled={!screened.length} onClick={download}>
              <Download className="h-4 w-4" />
              Export CSV
            </Button>
          </div>
          <div className="mt-6 grid gap-3 sm:grid-cols-4">
            {[
              ['Total uploaded', candidates.length],
              ['Screened', screened.length],
              ['Ready to screen', ready],
              ['Average score', averageScore ?? '-'],
            ].map(([label, value]) => (
              <div key={label} className="rounded-2xl border border-slate-800 bg-slate-950/70 p-4">
                <p className="text-xs uppercase tracking-[.18em] text-slate-500">{label}</p>
                <p className="mt-2 text-2xl font-semibold text-slate-50">{value}</p>
              </div>
            ))}
          </div>
        </CardContent>
      </Card>

      {screened.length ? (
        <Card>
          <CardContent>
            <div className="grid gap-6 lg:grid-cols-[minmax(0,1.4fr)_minmax(260px,0.8fr)]">
              <section>
                <h3 className="text-lg font-semibold text-slate-50">Score distribution</h3>
                <div className="mt-5 h-64">
                  <ResponsiveContainer>
                    <BarChart data={screened.map((candidate) => ({ name: candidateName(candidate), score: candidate.aiScore }))}>
                      <XAxis dataKey="name" hide />
                      <YAxis domain={[0, 100]} />
                      <Tooltip />
                      <Bar dataKey="score" fill="#60a5fa" radius={[7, 7, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </section>

              <section>
                <h3 className="text-lg font-semibold text-slate-50">Matched vs missing skills</h3>
                {hasSkillTotals ? (
                  <>
                    <div className="mt-5 h-56">
                      <ResponsiveContainer>
                        <PieChart>
                          <Pie data={skillTotals} dataKey="value" nameKey="name" innerRadius={48} outerRadius={78} paddingAngle={4}>
                            {skillTotals.map((item, index) => (
                              <Cell key={item.name} fill={SKILL_COLORS[index]} />
                            ))}
                          </Pie>
                          <Tooltip />
                        </PieChart>
                      </ResponsiveContainer>
                    </div>
                    <div className="grid gap-2">
                      {skillTotals.map((item, index) => (
                        <div key={item.name} className="flex items-center justify-between rounded-2xl border border-slate-800 bg-slate-950/70 px-4 py-3 text-sm">
                          <span className="flex items-center gap-2 text-slate-300">
                            <span className="h-3 w-3 rounded-full" style={{ backgroundColor: SKILL_COLORS[index] }} />
                            {item.name}
                          </span>
                          <span className="font-semibold text-slate-50">{item.value}</span>
                        </div>
                      ))}
                    </div>
                  </>
                ) : (
                  <div className="mt-5 rounded-2xl border border-slate-800 bg-slate-950/70 p-5 text-sm text-slate-400">
                    No matched or missing skills have been saved yet.
                  </div>
                )}
              </section>
            </div>
          </CardContent>
        </Card>
      ) : null}

      <Card>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="text-xs uppercase tracking-[.14em] text-slate-500">
                <tr>
                  <th>Rank</th>
                  <th>Candidate</th>
                  <th>Score</th>
                  <th>Matched skills</th>
                  <th>Missing skills</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {candidates.map((candidate) => (
                  <tr key={candidate.candidateId} className="border-t border-slate-800">
                    <td className="py-4 text-slate-300">{candidate.status === 'SCREENED' ? screened.indexOf(candidate) + 1 : '-'}</td>
                    <td className="py-4">
                      <p className="font-medium text-slate-100">{candidateName(candidate)}</p>
                      {candidate.email ? <p className="text-slate-400">{candidate.email}</p> : null}
                    </td>
                    <td className="py-4 text-slate-100">
                      {candidate.status === 'SCREENED' ? `${candidate.aiScore} - ${scoreLabel(candidate.aiScore)} match` : 'Ready'}
                    </td>
                    <td className="py-4">{(candidate.matchedSkills || []).slice(0, 3).map((skill) => <Badge className="mr-1 text-[9px]" key={skill}>{skill}</Badge>)}</td>
                    <td className="py-4">{(candidate.missingSkills || []).slice(0, 3).map((skill) => <Badge className="mr-1 text-[9px]" key={skill}>{skill}</Badge>)}</td>
                    <td className="py-4"><Badge>{candidate.status === 'SCREENED' ? 'Screened' : 'Ready'}</Badge></td>
                    <td className="py-4">
                      <Button size="icon" variant="ghost" onClick={() => setDetailsCandidate(candidate)} aria-label={`View ${candidateName(candidate)} details`}>
                        <Eye className="h-4 w-4" />
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>

      <CandidateDetailsDialog candidate={detailsCandidate} onClose={() => setDetailsCandidate(null)} />
    </section>
  )
}