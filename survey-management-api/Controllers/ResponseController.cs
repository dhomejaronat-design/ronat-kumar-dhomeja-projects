using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SurveyAPI.Data;
using SurveyAPI.DTOs;
using SurveyAPI.Models;

namespace SurveyAPI.Controllers
{
    [ApiController]
    [Route("api/[controller]")]
    public class ResponseController : ControllerBase
    {
        private readonly AppDbContext _context;

        public ResponseController(AppDbContext context)
        {
            _context = context;
        }

        [HttpPost]
        public async Task<IActionResult> Submit([FromBody] ResponseSubmitDto dto)
        {
            var survey = await _context.Surveys
                .Include(s => s.Questions)
                .FirstOrDefaultAsync(s => s.Id == dto.SurveyId);

            if (survey == null)
            {
                return BadRequest(new { message = "Survey not found." });
            }

            var response = new Response
            {
                SurveyId = dto.SurveyId,
                ParticipantName = dto.ParticipantName,
                ParticipantEmail = dto.ParticipantEmail,
                SubmittedAt = DateTime.Now
            };

            _context.Responses.Add(response);
            await _context.SaveChangesAsync();

            var answers = dto.Answers.Select(a => new Answer
            {
                ResponseId = response.Id,
                QuestionId = a.QuestionId,
                AnswerText = a.AnswerText,
                SelectedOptionId = a.SelectedOptionId
            }).ToList();

            _context.Answers.AddRange(answers);
            await _context.SaveChangesAsync();

            return Ok(new
            {
                message = "Response submitted successfully",
                responseId = response.Id
            });
        }

        [HttpGet("survey/{surveyId}")]
        public async Task<IActionResult> GetBySurvey(int surveyId)
        {
            var responses = await _context.Responses
                .Where(r => r.SurveyId == surveyId)
                .Select(r => new
                {
                    r.Id,
                    r.SurveyId,
                    r.ParticipantName,
                    r.ParticipantEmail,
                    r.SubmittedAt
                })
                .ToListAsync();

            return Ok(responses);
        }

        [HttpGet("{responseId}")]
        public async Task<IActionResult> GetById(int responseId)
        {
            var response = await _context.Responses
                .Include(r => r.Answers)
                .FirstOrDefaultAsync(r => r.Id == responseId);

            if (response == null)
            {
                return NotFound(new { message = "Response not found." });
            }

            var result = new
            {
                response.Id,
                response.SurveyId,
                response.ParticipantName,
                response.ParticipantEmail,
                response.SubmittedAt,
                Answers = response.Answers.Select(a => new
                {
                    a.Id,
                    a.QuestionId,
                    a.AnswerText,
                    a.SelectedOptionId
                })
            };

            return Ok(result);
        }
    }
}