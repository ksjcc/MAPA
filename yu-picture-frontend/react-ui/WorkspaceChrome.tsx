/** @jsxImportSource react */
import { useEffect } from 'react'
import './yunpicture.css'
import './workspace.css'

interface Props { spaceId: string; onReady: () => void }

export default function WorkspaceChrome({ spaceId, onReady }: Props) {
  useEffect(() => {
    onReady()
  }, [onReady])

  return (
    <div className="yp yp-gallery-shell">
      <div className="yp-resizable-group">
        <div
          className="yp-library-content"
          id={`gallery-workspace-main-${spaceId}`}
          style={{ flex: 1 }}
        />
      </div>
    </div>
  )
}
