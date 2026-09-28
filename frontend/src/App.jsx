import { useState, useEffect } from 'react'
import './App.css'

function App() {
  const [health, setHealth] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  const checkBackendHealth = async () => {
    setLoading(true)
    setError(null)
    try {
      const res = await fetch('/api/health')
      if (!res.ok) throw new Error(`HTTP ${res.status}`)
      const data = await res.json()
      setHealth(data)
    } catch (err) {
      setError(err.message || 'Cannot connect to backend')
      setHealth({
        status: 'STANDBY',
        service: 'ipoms-backend',
        note: 'Backend is offline or running on another port. Start Spring Boot at :8080 or via Docker Staging.',
        timestamp: new Date().toISOString()
      })
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    checkBackendHealth()
  }, [])

  return (
    <div className="ipoms-container">
      <header className="ipoms-header">
        <div className="badge-tag">SEP490 • GROUP 42</div>
        <h1 className="title">IPOMS Application Hub</h1>
        <p className="subtitle">
          Integrated Production Process & Operations Management System for Lens Manufacturing Factory
        </p>
      </header>

      <section className="status-banner">
        <div className="status-card">
          <div className="status-header">
            <span className={`status-indicator ${health?.status === 'UP' ? 'online' : 'standby'}`}></span>
            <h3>Backend API Service</h3>
            <button className="refresh-btn" onClick={checkBackendHealth} disabled={loading}>
              {loading ? 'Checking...' : 'Refresh Status'}
            </button>
          </div>
          <div className="status-details">
            <div className="metric">
              <span className="label">Status:</span>
              <span className={`val ${health?.status === 'UP' ? 'text-success' : 'text-warning'}`}>
                {health?.status || 'CHECKING'}
              </span>
            </div>
            <div className="metric">
              <span className="label">Service Name:</span>
              <span className="val">{health?.service || 'ipoms-backend'}</span>
            </div>
            <div className="metric">
              <span className="label">Environment:</span>
              <span className="val">{health?.profile || 'development / docker'}</span>
            </div>
            {health?.note && (
              <p className="status-note">{health.note}</p>
            )}
          </div>
        </div>
      </section>

      <section className="grid-stack">
        <div className="card">
          <div className="card-icon">⚡</div>
          <h3>Frontend</h3>
          <p className="card-desc">React 19 + Vite 6 + Nginx Alpine</p>
          <ul className="feature-list">
            <li>Lightning-fast HMR</li>
            <li>Production-ready Docker multi-stage build</li>
            <li>GitHub Actions CI workflow</li>
          </ul>
        </div>

        <div className="card">
          <div className="card-icon">☕</div>
          <h3>Backend</h3>
          <p className="card-desc">Spring Boot 3.3 + Java 21</p>
          <ul className="feature-list">
            <li>RESTful APIs & Actuator Health</li>
            <li>Spring Data JPA & Validation</li>
            <li>Maven Wrapper included (zero setup)</li>
          </ul>
        </div>

        <div className="card">
          <div className="card-icon">🐘</div>
          <h3>Database & Seed</h3>
          <p className="card-desc">PostgreSQL 16 + Auto-seed Data</p>
          <ul className="feature-list">
            <li>Local dev container with persistent volume</li>
            <li>Pre-seeded roles & administrator account</li>
            <li>pgAdmin 4 web management included</li>
          </ul>
        </div>

        <div className="card">
          <div className="card-icon">🚀</div>
          <h3>DevOps & Staging</h3>
          <p className="card-desc">Docker Compose & Nginx Gateway</p>
          <ul className="feature-list">
            <li>Reverse proxy route <code>/api</code> and <code>/</code></li>
            <li>CI testing pipeline for pull requests</li>
            <li>Standardized Conventional Commits</li>
          </ul>
        </div>
      </section>

      <footer className="ipoms-footer">
        <p>Docs available in <code>/docs</code> • SEP490 Capstone Project 2026</p>
      </footer>
    </div>
  )
}

export default App
