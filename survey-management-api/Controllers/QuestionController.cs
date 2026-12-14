using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SurveyAPI.Data;
using SurveyAPI.DTOs;
using SurveyAPI.Models;

namespace SurveyAPI.Controllers
{
    [ApiController]
    [Route("api/[controller]")]
    public class QuestionController : ControllerBase
    {
        private readonly AppDbContext _context;

        public QuestionController(AppDbContext context)
        {
            _context = context;
        }

        [HttpPost]
        public async Task<IActionResult> Create([FromBody] QuestionCreateDto dto)
        {
            var surveyExists = await _context.Surveys.AnyAsync(s => s.Id == dto.SurveyId);
            if (!surveyExists)
            {
                return BadRequest(new { message = "Survey does not exist." });
            }

            var question = new Question
            {
                SurveyId = dto.SurveyId,
                QuestionText = dto.QuestionText,
                QuestionType = dto.QuestionType,
                IsRequired = dto.IsRequired,
                OrderNumber = dto.OrderNumber
            };

            _context.Questions.Add(question);
            await _context.SaveChangesAsync();

            return Ok(question);
        }

        [HttpGet("survey/{surveyId}")]
        public async Task<IActionResult> GetBySurvey(int surveyId)
        {
            var questions = await _context.Questions
                .Where(q => q.SurveyId == surveyId)
                .OrderBy(q => q.OrderNumber)
                .ToListAsync();

            return Ok(questions);
        }

        [HttpGet("{id}")]
        public async Task<IActionResult> GetById(int id)
        {
            var question = await _context.Questions
                .Include(q => q.QuestionOptions)
                .FirstOrDefaultAsync(q => q.Id == id);

            if (question == null)
            {
                return NotFound(new { message = "Question not found." });
            }

            return Ok(question);
        }

        [HttpPut("{id}")]
        public async Task<IActionResult> Update(int id, [FromBody] QuestionUpdateDto dto)
        {
            var question = await _context.Questions.FindAsync(id);
            if (question == null)
            {
                return NotFound(new { message = "Question not found." });
            }

            question.QuestionText = dto.QuestionText;
            question.QuestionType = dto.QuestionType;
            question.IsRequired = dto.IsRequired;
            question.OrderNumber = dto.OrderNumber;

            await _context.SaveChangesAsync();

            return Ok(question);
        }

        [HttpDelete("{id}")]
        public async Task<IActionResult> Delete(int id)
        {
            var question = await _context.Questions.FindAsync(id);
            if (question == null)
            {
                return NotFound(new { message = "Question not found." });
            }

            _context.Questions.Remove(question);
            await _context.SaveChangesAsync();

            return Ok(new { message = "Question deleted successfully." });
        }
    }
}