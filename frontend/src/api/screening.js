import api from './axios'
const message=(e,f)=>e?.response?.data?.message||f
export async function screenCandidates(jobId){try{return (await api.post(`/api/jobs/${jobId}/screen`)).data}catch(e){throw new Error(message(e,'Screening is unavailable right now.'), { cause: e })}}
export async function getCandidates(jobId){try{return (await api.get(`/api/jobs/${jobId}/candidates`)).data}catch(e){throw new Error(message(e,'Could not load candidate results.'), { cause: e })}}

